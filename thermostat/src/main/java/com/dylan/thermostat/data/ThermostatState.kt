package com.dylan.thermostat.data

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
            else -> this
        }
    }
}
