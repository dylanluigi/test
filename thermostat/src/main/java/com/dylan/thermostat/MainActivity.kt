package com.dylan.thermostat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dylan.thermostat.data.BrokerSettings
import com.dylan.thermostat.data.Conn
import com.dylan.thermostat.data.MqttRepo
import com.dylan.thermostat.ui.Actions
import com.dylan.thermostat.ui.HomeScreen
import com.dylan.thermostat.ui.SettingsScreen
import com.dylan.thermostat.ui.ThermoTheme
import com.dylan.thermostat.widget.WidgetStore
import com.dylan.thermostat.widget.WidgetUpdater
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class MainActivity : ComponentActivity() {

    @OptIn(FlowPreview::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WidgetUpdater.schedule(this)
        setContent {
            ThermoTheme {
                val ctx = LocalContext.current
                val state by MqttRepo.state.collectAsStateWithLifecycle()
                val conn by MqttRepo.conn.collectAsStateWithLifecycle()
                val error by MqttRepo.error.collectAsStateWithLifecycle()
                var settings by remember { mutableStateOf(BrokerSettings.load(ctx)) }
                var showSettings by remember { mutableStateOf(!settings.isComplete) }

                // Keep the home-screen widget in step with what the app sees.
                LaunchedEffect(Unit) {
                    MqttRepo.state
                        .map { WidgetStore.Snapshot.from(it) }
                        .distinctUntilChanged()
                        .debounce(1500)
                        .collect { snap ->
                            if (snap.hasData) {
                                WidgetStore.save(ctx, snap)
                                WidgetUpdater.refreshWidgets(ctx)
                            }
                        }
                }

                if (showSettings) {
                    BackHandler(enabled = settings.isComplete) { showSettings = false }
                    SettingsScreen(
                        initial = settings,
                        error = if (conn == Conn.Failed) error else null,
                        canClose = settings.isComplete,
                        onSave = {
                            BrokerSettings.save(ctx, it)
                            settings = it
                            MqttRepo.connect(it)
                            showSettings = false
                        },
                        onClose = { showSettings = false },
                    )
                } else {
                    HomeScreen(
                        s = state, conn = conn, error = error,
                        act = Actions(
                            setTarget = MqttRepo::setTarget,
                            setHeating = MqttRepo::setHeating,
                            setHotWater = MqttRepo::setHotWater,
                            setSchedule = MqttRepo::setSchedule,
                            openSettings = { showSettings = true },
                        ),
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        MqttRepo.start(this)
    }

    override fun onStop() {
        super.onStop()
        MqttRepo.stop()   // no background connection: saves battery and broker quota
    }
}
