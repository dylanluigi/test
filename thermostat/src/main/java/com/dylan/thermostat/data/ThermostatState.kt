package com.dylan.thermostat.data

/** One day of efficiency counters (all `null` until the thermostat has reported them). */
data class EnergyDay(
    val burnerHours: Float? = null,
    val starts: Float? = null,
    val shortCycles: Float? = null,
    val condensingPct: Float? = null,
    val flowAvg: Float? = null,
    val returnAvg: Float? = null,
    val degreeDays: Float? = null,
    val gasKwh: Float? = null,
    val costEur: Float? = null,
) {
    val hasData: Boolean get() = burnerHours != null
}

/** Snapshot of everything the thermostat reports. `null` = not received yet / unknown. */
data class ThermostatState(
    val online: Boolean? = null,
    val roomTemp: Float? = null,
    val humidity: Float? = null,
    val target: Float? = null,
    val mode: String? = null,
    val action: String? = null,
    val flame: Boolean? = null,
    val dhwActive: Boolean? = null,
    val boilerLink: Boolean? = null,
    val boilerFault: Boolean? = null,
    val flowTemp: Float? = null,
    val returnTemp: Float? = null,
    val modulation: Float? = null,
    val heatDemand: Float? = null,
    val flowRequest: Float? = null,
    val outsideTemp: Float? = null,
    val dhwEnabled: Boolean? = null,
    val dhwSetpoint: Float? = null,
    val scheduleEnabled: Boolean? = null,
    val comfortTemp: Float? = null,
    val ecoTemp: Float? = null,
    val weekdayStartMin: Int? = null,
    val weekendStartMin: Int? = null,
    val ecoStartMin: Int? = null,
    val outsideSource: String? = null,
    val burnerHoursTotal: Float? = null,
    val today: EnergyDay = EnergyDay(),
    val yesterday: EnergyDay = EnergyDay(),
) {
    val heatingOn: Boolean get() = mode == "heat"

    /** Pure reducer: fold one MQTT message into the state (unknown topics are ignored). */
    fun reduce(topic: String, payload: String): ThermostatState {
        val p = payload.trim()
        val f = p.toFloatOrNull()?.takeIf { it.isFinite() }
        val b = when (p.uppercase()) { "ON" -> true; "OFF" -> false; else -> null }
        return when (topic) {
            Topics.STATUS -> copy(online = p.equals("online", ignoreCase = true))
            Topics.ROOM -> copy(roomTemp = f)
            Topics.HUMIDITY -> copy(humidity = f)
            Topics.TARGET -> copy(target = f)
            Topics.MODE -> copy(mode = p.lowercase())
            Topics.ACTION -> copy(action = p.lowercase())
            Topics.FLAME -> copy(flame = b)
            Topics.DHW_ACTIVE -> copy(dhwActive = b)
            Topics.BOILER_LINK -> copy(boilerLink = b)
            Topics.BOILER_FAULT -> copy(boilerFault = b)
            Topics.FLOW -> copy(flowTemp = f)
            Topics.RETURN -> copy(returnTemp = f)
            Topics.MODULATION -> copy(modulation = f)
            Topics.DEMAND -> copy(heatDemand = f)
            Topics.FLOW_REQUEST -> copy(flowRequest = f)
            Topics.OUTSIDE -> copy(outsideTemp = f)
            Topics.DHW_ON -> copy(dhwEnabled = b)
            Topics.DHW_SET -> copy(dhwSetpoint = f)
            Topics.SCHEDULE -> copy(scheduleEnabled = b)
            Topics.COMFORT -> copy(comfortTemp = f)
            Topics.ECO -> copy(ecoTemp = f)
            Topics.WEEKDAY_START -> copy(weekdayStartMin = f?.let { Math.round(it) })
            Topics.WEEKEND_START -> copy(weekendStartMin = f?.let { Math.round(it) })
            Topics.ECO_START -> copy(ecoStartMin = f?.let { Math.round(it) })
            Topics.OUTSIDE_SRC -> copy(outsideSource = p.ifBlank { null })
            Topics.BURN_H_TOTAL -> copy(burnerHoursTotal = f)
            Topics.BURN_H -> copy(today = today.copy(burnerHours = f))
            Topics.STARTS -> copy(today = today.copy(starts = f))
            Topics.SHORT -> copy(today = today.copy(shortCycles = f))
            Topics.COND -> copy(today = today.copy(condensingPct = f))
            Topics.FLOW_AVG -> copy(today = today.copy(flowAvg = f))
            Topics.RET_AVG -> copy(today = today.copy(returnAvg = f))
            Topics.HDD -> copy(today = today.copy(degreeDays = f))
            Topics.BURN_H_Y -> copy(yesterday = yesterday.copy(burnerHours = f))
            Topics.STARTS_Y -> copy(yesterday = yesterday.copy(starts = f))
            Topics.SHORT_Y -> copy(yesterday = yesterday.copy(shortCycles = f))
            Topics.COND_Y -> copy(yesterday = yesterday.copy(condensingPct = f))
            Topics.FLOW_AVG_Y -> copy(yesterday = yesterday.copy(flowAvg = f))
            Topics.RET_AVG_Y -> copy(yesterday = yesterday.copy(returnAvg = f))
            Topics.HDD_Y -> copy(yesterday = yesterday.copy(degreeDays = f))
            Topics.GAS_KWH -> copy(today = today.copy(gasKwh = f))
            Topics.GAS_KWH_Y -> copy(yesterday = yesterday.copy(gasKwh = f))
            Topics.COST -> copy(today = today.copy(costEur = f))
            Topics.COST_Y -> copy(yesterday = yesterday.copy(costEur = f))
            else -> this
        }
    }
}
