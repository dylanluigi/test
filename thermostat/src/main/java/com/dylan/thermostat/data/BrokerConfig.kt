package com.dylan.thermostat.data

import android.content.Context
import java.util.UUID

data class BrokerConfig(
    val host: String = "",
    val port: Int = 8883,
    val tls: Boolean = true,
    val username: String = "",
    val password: String = "",
    val clientId: String = "",
) {
    val isComplete: Boolean get() = host.isNotBlank() && username.isNotBlank() && port in 1..65535
    val uri: String get() = (if (tls) "ssl://" else "tcp://") + host.trim() + ":" + port
}

/**
 * Stores the broker settings in the app's private SharedPreferences. Nothing is hard-coded:
 * the repository is public, so the address and credentials are entered on the phone only.
 */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("broker", Context.MODE_PRIVATE)

    fun load(): BrokerConfig {
        var id = prefs.getString("clientId", null)
        if (id.isNullOrBlank()) {
            // Unique per install, so the app never kicks another client (e.g. a dashboard app) off.
            id = "thermo-app-" + UUID.randomUUID().toString().take(8)
            prefs.edit().putString("clientId", id).apply()
        }
        return BrokerConfig(
            host = prefs.getString("host", "") ?: "",
            port = prefs.getInt("port", 8883),
            tls = prefs.getBoolean("tls", true),
            username = prefs.getString("username", "") ?: "",
            password = prefs.getString("password", "") ?: "",
            clientId = id,
        )
    }

    fun save(c: BrokerConfig) {
        prefs.edit()
            .putString("host", c.host.trim())
            .putInt("port", c.port)
            .putBoolean("tls", c.tls)
            .putString("username", c.username.trim())
            .putString("password", c.password)
            .apply()
    }
}
