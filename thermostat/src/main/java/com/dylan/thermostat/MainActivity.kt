package com.dylan.thermostat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.dylan.thermostat.ui.ThermoTheme
import com.dylan.thermostat.ui.ThermostatApp
import com.dylan.thermostat.ui.ThermostatViewModel

class MainActivity : ComponentActivity() {
    private val vm: ThermostatViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val clear = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(clear, clear),
            navigationBarStyle = SystemBarStyle.light(clear, clear),
        )
        setContent { ThermoTheme { ThermostatApp(vm) } }
    }

    // Live connection only while the app is on screen: no background battery use.
    override fun onStart() { super.onStart(); vm.start() }
    override fun onStop() { vm.stop(); super.onStop() }
}
