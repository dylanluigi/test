package com.dylan.thermostat.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dylan.thermostat.data.BrokerConfig
import com.dylan.thermostat.data.ConnState
import com.dylan.thermostat.data.MqttRepository
import com.dylan.thermostat.data.SettingsStore
import com.dylan.thermostat.data.ThermostatState
import com.dylan.thermostat.data.Topics
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
