package com.dylan.thermostat.data

import android.content.Context

/** Connection details for the MQTT broker. Stored only on this phone (app-private storage). */
data class BrokerSettings(
    val host: String = DEFAULT_HOST,
    val port: Int = 8883,
    val username: String = "Phone",
    val password: String = "",
) {
    val isComplete: Boolean get() = host.isNotBlank() && username.isNotBlank() && password.isNotEmpty()
    val uri: String get() = "ssl://$host:$port"

    companion object {
        const val DEFAULT_HOST = "zaf271a2.ala.eu-central-1.emqxsl.com"
        private const val PREFS = "broker"

        fun load(ctx: Context): BrokerSettings {
            val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            return BrokerSettings(
                host = p.getString("host", DEFAULT_HOST) ?: DEFAULT_HOST,
                port = p.getInt("port", 8883),
                username = p.getString("user", "Phone") ?: "Phone",
                password = p.getString("pass", "") ?: "",
            )
        }

        fun save(ctx: Context, s: BrokerSettings) {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("host", s.host.trim())
                .putInt("port", s.port)
                .putString("user", s.username.trim())
                .putString("pass", s.password)
                .apply()
        }
    }
}
