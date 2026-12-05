package com.dylan.thermostat.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThermostatStateTest {
    private val s0 = ThermostatState()

    @Test fun parsesNumbers() {
        assertEquals(21.5f, s0.reduce(Topics.TARGET, "21.5").target)
        assertEquals(22.8f, s0.reduce(Topics.ROOM, " 22.8\n").roomTemp)
    }

    @Test fun nanAndGarbageBecomeNull() {
        assertNull(s0.reduce(Topics.ROOM, "nan").roomTemp)
        assertNull(s0.reduce(Topics.ROOM, "NaN").roomTemp)
        assertNull(s0.reduce(Topics.FLOW, "abc").flowTemp)
    }

    @Test fun parsesSwitchesAndModes() {
        assertEquals(true, s0.reduce(Topics.FLAME, "ON").flame)
        assertEquals(false, s0.reduce(Topics.SCHEDULE, "OFF").scheduleEnabled)
        val heat = s0.reduce(Topics.MODE, "HEAT")
        assertTrue(heat.heatingOn)
        assertFalse(heat.reduce(Topics.MODE, "off").heatingOn)
        assertEquals("idle", s0.reduce(Topics.ACTION, "IDLE").action)
    }

    @Test fun statusAndUnknownTopics() {
        assertEquals(true, s0.reduce(Topics.STATUS, "online").online)
        assertEquals(false, s0.reduce(Topics.STATUS, "offline").online)
        assertEquals(s0, s0.reduce("thermostat/sensor/wi-fi_signal/state", "-60"))
    }

    @Test fun parsesEnergyCounters() {
        val s = s0.reduce(Topics.BURN_H, "1.25").reduce(Topics.STARTS_Y, "7")
            .reduce(Topics.COND_Y, "nan").reduce(Topics.OUTSIDE_SRC, "Open-Meteo")
        assertEquals(1.25f, s.today.burnerHours)
        assertEquals(7f, s.yesterday.starts)
        assertNull(s.yesterday.condensingPct)
        assertFalse(s.yesterday.hasData)
        assertEquals("Open-Meteo", s.outsideSource)
    }
}
