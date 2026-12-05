package com.dylan.thermostat.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** One stored day: the thermostat's "yesterday" counters, saved on the phone. */
data class EnergyRecord(val date: LocalDate, val day: EnergyDay)

/**
 * Small on-phone history. Each time the app (or widget) sees a "yesterday" set, it is saved
 * under yesterday's date. Keeps the last [KEEP] days.
 */
class EnergyHistory(context: Context) {
    private val prefs = context.getSharedPreferences("energy_history", Context.MODE_PRIVATE)

    fun all(): List<EnergyRecord> {
        val arr = runCatching { JSONArray(prefs.getString("days", "[]")) }.getOrElse { JSONArray() }
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            runCatching {
                EnergyRecord(
                    LocalDate.parse(o.getString("d")),
                    EnergyDay(
                        burnerHours = o.f("h"), starts = o.f("s"), shortCycles = o.f("sc"),
                        condensingPct = o.f("c"), flowAvg = o.f("fa"), returnAvg = o.f("ra"),
                        degreeDays = o.f("dd"), gasKwh = o.f("kwh"), costEur = o.f("eur"),
                    ),
                )
            }.getOrNull()
        }.sortedByDescending { it.date }
    }

    /** Saves [yesterday] under yesterday's date (replacing an older copy of that day). */
    fun record(yesterday: EnergyDay, today: LocalDate = LocalDate.now()) {
        if (!yesterday.hasData) return
        val date = today.minusDays(1)
        val days = all().filter { it.date != date } + EnergyRecord(date, yesterday)
        val arr = JSONArray()
        days.sortedByDescending { it.date }.take(KEEP).forEach { r ->
            arr.put(JSONObject().apply {
                put("d", r.date.toString())
                r.day.burnerHours?.let { put("h", it.toDouble()) }
                r.day.starts?.let { put("s", it.toDouble()) }
                r.day.shortCycles?.let { put("sc", it.toDouble()) }
                r.day.condensingPct?.let { put("c", it.toDouble()) }
                r.day.flowAvg?.let { put("fa", it.toDouble()) }
                r.day.returnAvg?.let { put("ra", it.toDouble()) }
                r.day.degreeDays?.let { put("dd", it.toDouble()) }
                r.day.gasKwh?.let { put("kwh", it.toDouble()) }
                r.day.costEur?.let { put("eur", it.toDouble()) }
            })
        }
        prefs.edit().putString("days", arr.toString()).apply()
    }

    private fun JSONObject.f(k: String): Float? = if (has(k)) optDouble(k).toFloat().takeIf { it.isFinite() } else null

    companion object { const val KEEP = 60 }
}
