package com.dylan.thermostat.data

/**
 * MQTT topics published by the ESPHome firmware (`mqtt: topic_prefix: thermostat`).
 * ESPHome layout: <prefix>/<component>/<object_id>/state   (retained)
 *                 <prefix>/<component>/<object_id>/command (we publish, never retained)
 */
object Topics {
    private const val P = "thermostat"
    const val ALL = "$P/#"
    const val STATUS = "$P/status"                       // online | offline (birth / LWT)

    const val ROOM = "$P/sensor/room_temperature/state"
    const val HUMIDITY = "$P/sensor/main_unit_humidity/state"

    private const val CLIMATE = "$P/climate/heating"
    const val TARGET = "$CLIMATE/target_temperature/state"
    const val TARGET_CMD = "$CLIMATE/target_temperature/command"
    const val MODE = "$CLIMATE/mode/state"               // heat | off
    const val MODE_CMD = "$CLIMATE/mode/command"
    const val ACTION = "$CLIMATE/action/state"           // heating | idle | off

    const val FLAME = "$P/binary_sensor/boiler_flame/state"
    const val DHW_ACTIVE = "$P/binary_sensor/boiler_hot_water_active/state"
    const val BOILER_LINK = "$P/binary_sensor/boiler_connected/state"
    const val BOILER_FAULT = "$P/binary_sensor/boiler_fault/state"
    const val FLOW = "$P/sensor/boiler_flow_temperature/state"
    const val RETURN = "$P/sensor/boiler_return_temperature/state"
    const val MODULATION = "$P/sensor/boiler_modulation/state"
    const val DEMAND = "$P/sensor/heat_demand/state"
    const val FLOW_REQUEST = "$P/sensor/flow_setpoint_requested/state"
    const val OUTSIDE = "$P/sensor/outside_temperature_used/state"

    const val DHW_ON = "$P/switch/hot_water_enabled/state"
    const val DHW_ON_CMD = "$P/switch/hot_water_enabled/command"
    const val DHW_SET = "$P/number/hot_water_setpoint/state"
    const val DHW_SET_CMD = "$P/number/hot_water_setpoint/command"

    const val SCHEDULE = "$P/switch/schedule_enabled/state"
    const val SCHEDULE_CMD = "$P/switch/schedule_enabled/command"
    const val COMFORT = "$P/number/comfort_temperature/state"
    const val COMFORT_CMD = "$P/number/comfort_temperature/command"
    const val ECO = "$P/number/eco_temperature/state"
    const val ECO_CMD = "$P/number/eco_temperature/command"
    // Schedule start times, minutes since midnight (390 = 06:30); saved in the thermostat's flash
    const val WEEKDAY_START = "$P/number/weekday_comfort_start/state"
    const val WEEKDAY_START_CMD = "$P/number/weekday_comfort_start/command"
    const val WEEKEND_START = "$P/number/weekend_comfort_start/state"
    const val WEEKEND_START_CMD = "$P/number/weekend_comfort_start/command"
    const val ECO_START = "$P/number/eco_start/state"
    const val ECO_START_CMD = "$P/number/eco_start/command"

    // --- efficiency counters (firmware resets "today" at local midnight, keeps "yesterday")
    const val OUTSIDE_SRC = "$P/sensor/outside_temperature_source/state"   // Open-Meteo | Home Assistant | Fallback …
    const val BURN_H = "$P/sensor/burner_hours_today/state"
    const val BURN_H_Y = "$P/sensor/burner_hours_yesterday/state"
    const val BURN_H_TOTAL = "$P/sensor/burner_hours_total/state"
    const val STARTS = "$P/sensor/burner_starts_today/state"
    const val STARTS_Y = "$P/sensor/burner_starts_yesterday/state"
    const val SHORT = "$P/sensor/short_cycles_today/state"
    const val SHORT_Y = "$P/sensor/short_cycles_yesterday/state"
    const val COND = "$P/sensor/condensing_share_today/state"
    const val COND_Y = "$P/sensor/condensing_share_yesterday/state"
    const val FLOW_AVG = "$P/sensor/avg_flow_while_burning_today/state"
    const val FLOW_AVG_Y = "$P/sensor/avg_flow_while_burning_yesterday/state"
    const val RET_AVG = "$P/sensor/avg_return_while_burning_today/state"
    const val RET_AVG_Y = "$P/sensor/avg_return_while_burning_yesterday/state"
    const val HDD = "$P/sensor/degree-days_today/state"
    const val HDD_Y = "$P/sensor/degree-days_yesterday/state"
    const val GAS_KWH = "$P/sensor/gas_used_today/state"          // estimate: burner hours × avg kW
    const val GAS_KWH_Y = "$P/sensor/gas_used_yesterday/state"
    const val COST = "$P/sensor/gas_cost_today/state"              // € incl. VAT, variable part only
    const val COST_Y = "$P/sensor/gas_cost_yesterday/state"
}
