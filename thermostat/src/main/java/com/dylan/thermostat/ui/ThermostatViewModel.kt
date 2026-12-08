package com.dylan.thermostat.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dylan.thermostat.data.BrokerConfig
import com.dylan.thermostat.data.ConnState
import com.dylan.thermostat.data.EnergyHistory
import com.dylan.thermostat.data.EnergyRecord
import com.dylan.thermostat.data.MqttRepository
import com.dylan.thermostat.data.SettingsStore
import com.dylan.thermostat.data.ThermostatState
import com.dylan.thermostat.data.Topics
import com.dylan.thermostat.widget.WidgetStore
import com.dylan.thermostat.widget.WidgetUpdater
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.Locale

class ThermostatViewModel(app: Application) : AndroidViewModel(app) {
    private val store = SettingsStore(app)
    private val repo = MqttRepository(viewModelScope)

    val state: StateFlow<ThermostatState> = repo.state
    val connection: StateFlow<ConnState> = repo.connection

    private val _config = MutableStateFlow(store.load())
    val config: StateFlow<BrokerConfig> = _config.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages

    private val debounce = mutableMapOf<String, Job>()

    private val historyStore = EnergyHistory(app)
    private val _history = MutableStateFlow(historyStore.all())
    /** Saved daily energy counters, newest first. */
    val history: StateFlow<List<EnergyRecord>> = _history.asStateFlow()

    init {
        WidgetUpdater.schedule(app)
        observeForWidgetAndHistory()
    }

    @OptIn(FlowPreview::class)
    private fun observeForWidgetAndHistory() {
        val ctx = getApplication<Application>()
        // Keep the home-screen widget in step with what the app sees.
        viewModelScope.launch {
            state.map { WidgetStore.Snapshot.from(it) }.distinctUntilChanged().debounce(1500).collect { snap ->
                if (snap.hasData) {
                    WidgetStore.save(ctx, snap)
                    WidgetUpdater.redraw(ctx)
                }
            }
        }
        // Save each "yesterday" set the thermostat reports.
        viewModelScope.launch {
            state.map { it.yesterday }.distinctUntilChanged().debounce(3000).collect { y ->
                if (y.hasData) {
                    historyStore.record(y)
                    _history.value = historyStore.all()
                }
            }
        }
    }

    fun start() = repo.connect(_config.value)
    fun stop() = repo.disconnect()

    fun saveConfig(c: BrokerConfig) {
        val merged = c.copy(clientId = _config.value.clientId)
        store.save(merged)
        _config.value = merged
        repo.disconnect()
        repo.connect(merged)
    }

    fun setHeating(on: Boolean) = send(Topics.MODE_CMD, Topics.MODE, if (on) "heat" else "off")
    fun setDhw(on: Boolean) = send(Topics.DHW_ON_CMD, Topics.DHW_ON, onOff(on))
    fun setSchedule(on: Boolean) = send(Topics.SCHEDULE_CMD, Topics.SCHEDULE, onOff(on))

    fun setTarget(v: Float) = sendDebounced(Topics.TARGET_CMD, Topics.TARGET, v.coerceIn(10f, 26f))
    fun setComfort(v: Float) = sendDebounced(Topics.COMFORT_CMD, Topics.COMFORT, v.coerceIn(15f, 25f))
    fun setEco(v: Float) = sendDebounced(Topics.ECO_CMD, Topics.ECO, v.coerceIn(10f, 22f))
    fun setDhwSetpoint(v: Float) = sendDebounced(Topics.DHW_SET_CMD, Topics.DHW_SET, v.coerceIn(40f, 60f))

    /** Schedule start times in minutes since midnight; the firmware stores them in 5-minute steps. */
    fun setWeekdayStart(min: Int) = send(Topics.WEEKDAY_START_CMD, Topics.WEEKDAY_START, snap5(min))
    fun setWeekendStart(min: Int) = send(Topics.WEEKEND_START_CMD, Topics.WEEKEND_START, snap5(min))
    fun setEcoStart(min: Int) = send(Topics.ECO_START_CMD, Topics.ECO_START, snap5(min))
    private fun snap5(min: Int) = (((min + 2) / 5 * 5) % 1440).toString()

    private fun onOff(on: Boolean) = if (on) "ON" else "OFF"

    private fun send(cmd: String, stateTopic: String, payload: String) {
        if (!repo.isConnected) { _messages.tryEmit("Not connected to the thermostat"); return }
        repo.applyLocal(stateTopic, payload)
        if (!repo.publish(cmd, payload)) _messages.tryEmit("Couldn't send, try again")
    }

    /** Numbers: update the screen instantly, publish once the user stops tapping (400 ms). */
    private fun sendDebounced(cmd: String, stateTopic: String, v: Float) {
        if (!repo.isConnected) { _messages.tryEmit("Not connected to the thermostat"); return }
        val payload = String.format(Locale.US, "%.1f", v)
        repo.applyLocal(stateTopic, payload)
        debounce[cmd]?.cancel()
        debounce[cmd] = viewModelScope.launch {
            delay(400)
            if (!repo.publish(cmd, payload)) _messages.tryEmit("Couldn't send, try again")
        }
    }

    override fun onCleared() { repo.disconnect() }
}
