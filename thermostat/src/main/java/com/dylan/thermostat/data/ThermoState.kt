package com.dylan.thermostat.data

/**
 * Everything the ESP32 thermostat publishes over MQTT (ESPHome, topic prefix "thermostat").
 * Null = not received yet.
 */
data class ThermoState(
    val online: Boolean? = null,
    val roomTemp: Float? = null,
    val humidity: Float? = null,
    val target: Float? = null,
    val mode: String? = null,            // "heat" | "off"
    val action: String? = null,          // "heating" | "idle" | "off"
    val flame: Boolean? = null,
    val boilerHeating: Boolean? = null,
    val boilerConnected: Boolean? = null,
    val boilerFault: Boolean? = null,
    val flowTemp: Float? = null,
    val returnTemp: Float? = null,
    val flowRequested: Float? = null,
    val heatDemand: Float? = null,
    val modulation: Float? = null,
    val outsideTemp: Float? = null,
    val hotWater: Boolean? = null,
    val schedule: Boolean? = null,
    val comfort: Float? = null,
    val eco: Float? = null,
    val wifiSignal: Float? = null,
) {
    val heatingOn: Boolean get() = mode == "heat"
    val isHeating: Boolean get() = action == "heating"

    /** Apply one MQTT message; unknown topics leave the state unchanged. */
    fun update(topic: String, payload: String): ThermoState {
        val p = payload.trim()
        fun f(): Float? = p.toFloatOrNull()?.takeIf { !it.isNaN() }   // ESPHome sends "nan" when unknown
        fun b(): Boolean? = when (p.uppercase()) { "ON" -> true; "OFF" -> false; else -> null }
        return when (topic) {
            Topics.STATUS -> copy(online = p == "online")
            Topics.ROOM -> copy(roomTemp = f())
            Topics.HUMIDITY -> copy(humidity = f())
            Topics.TARGET -> copy(target = f())
            Topics.MODE -> copy(mode = p.lowercase())
            Topics.ACTION -> copy(action = p.lowercase())
            Topics.FLAME -> copy(flame = b())
            Topics.BOILER_HEATING -> copy(boilerHeating = b())
            Topics.BOILER_CONNECTED -> copy(boilerConnected = b())
            Topics.BOILER_FAULT -> copy(boilerFault = b())
            Topics.FLOW -> copy(flowTemp = f())
            Topics.RETURN -> copy(returnTemp = f())
            Topics.FLOW_REQ -> copy(flowRequested = f())
            Topics.DEMAND -> copy(heatDemand = f())
            Topics.MODULATION -> copy(modulation = f())
            Topics.OUTSIDE -> copy(outsideTemp = f())
            Topics.HOT_WATER -> copy(hotWater = b())
            Topics.SCHEDULE -> copy(schedule = b())
            Topics.COMFORT -> copy(comfort = f())
            Topics.ECO -> copy(eco = f())
            Topics.WIFI -> copy(wifiSignal = f())
            else -> this
        }
    }
}

object Topics {
    private const val P = "thermostat"
    const val ALL = "$P/#"
    const val STATUS = "$P/status"
    const val ROOM = "$P/sensor/room_temperature/state"
    const val HUMIDITY = "$P/sensor/main_unit_humidity/state"
    const val TARGET = "$P/climate/heating/target_temperature/state"
    const val TARGET_CMD = "$P/climate/heating/target_temperature/command"
    const val MODE = "$P/climate/heating/mode/state"
    const val MODE_CMD = "$P/climate/heating/mode/command"
    const val ACTION = "$P/climate/heating/action/state"
    const val FLAME = "$P/binary_sensor/boiler_flame/state"
    const val BOILER_HEATING = "$P/binary_sensor/boiler_heating_active/state"
    const val BOILER_CONNECTED = "$P/binary_sensor/boiler_connected/state"
    const val BOILER_FAULT = "$P/binary_sensor/boiler_fault/state"
    const val FLOW = "$P/sensor/boiler_flow_temperature/state"
    const val RETURN = "$P/sensor/boiler_return_temperature/state"
    const val FLOW_REQ = "$P/sensor/flow_setpoint_requested/state"
    const val DEMAND = "$P/sensor/heat_demand/state"
    const val MODULATION = "$P/sensor/boiler_modulation/state"
    const val OUTSIDE = "$P/sensor/outside_temperature_used/state"
    const val HOT_WATER = "$P/switch/hot_water_enabled/state"
    const val HOT_WATER_CMD = "$P/switch/hot_water_enabled/command"
    const val SCHEDULE = "$P/switch/schedule_enabled/state"
    const val SCHEDULE_CMD = "$P/switch/schedule_enabled/command"
    const val COMFORT = "$P/number/comfort_temperature/state"
    const val COMFORT_CMD = "$P/number/comfort_temperature/command"
    const val ECO = "$P/number/eco_temperature/state"
    const val ECO_CMD = "$P/number/eco_temperature/command"
    const val WIFI = "$P/sensor/wi-fi_signal/state"
}

/** Target temperature limits and step, matching the thermostat's climate component. */
object Limits {
    const val MIN = 10f
    const val MAX = 25f
    const val STEP = 0.5f
    fun clamp(t: Float): Float {
        val stepped = Math.round(t / STEP) * STEP
        return stepped.coerceIn(MIN, MAX)
    }
}
