package com.dylan.thermostat.widget

import android.content.Context
import com.dylan.thermostat.data.ThermoState

/** Last known values shown by the home-screen widget (the widget has no live connection). */
object WidgetStore {
    private const val PREFS = "widget"

    data class Snapshot(
        val room: Float? = null,
        val target: Float? = null,
        val humidity: Float? = null,
        val heatingOn: Boolean = false,
        val heating: Boolean = false,
        val flame: Boolean = false,
        val online: Boolean = false,
        val updatedAt: Long = 0L,
    ) {
        val hasData: Boolean get() = room != null || target != null

        companion object {
            fun from(s: ThermoState) = Snapshot(
                room = s.roomTemp,
                target = s.target,
                humidity = s.humidity,
                heatingOn = s.heatingOn,
                heating = s.isHeating,
                flame = s.flame == true,
                online = s.online == true,
            )
        }
    }

    fun save(ctx: Context, s: Snapshot) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply {
            putFloat("room", s.room ?: Float.NaN)
            putFloat("target", s.target ?: Float.NaN)
            putFloat("hum", s.humidity ?: Float.NaN)
            putBoolean("heatingOn", s.heatingOn)
            putBoolean("heating", s.heating)
            putBoolean("flame", s.flame)
            putBoolean("online", s.online)
            putLong("at", System.currentTimeMillis())
        }.apply()
    }

    fun load(ctx: Context): Snapshot {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        fun f(k: String) = p.getFloat(k, Float.NaN).takeIf { !it.isNaN() }
        return Snapshot(
            room = f("room"), target = f("target"), humidity = f("hum"),
            heatingOn = p.getBoolean("heatingOn", false),
            heating = p.getBoolean("heating", false),
            flame = p.getBoolean("flame", false),
            online = p.getBoolean("online", false),
            updatedAt = p.getLong("at", 0L),
        )
    }
}
