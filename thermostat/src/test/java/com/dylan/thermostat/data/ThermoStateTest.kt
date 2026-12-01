package com.dylan.thermostat.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThermoStateTest {

    @Test
    fun parsesTheValuesTheThermostatPublishes() {
        val s = ThermoState()
            .update(Topics.ROOM, "21.1")
            .update(Topics.TARGET, "19.0")
            .update(Topics.MODE, "heat")
            .update(Topics.ACTION, "heating")
            .update(Topics.FLAME, "OFF")
            .update(Topics.STATUS, "online")
            .update(Topics.HOT_WATER, "ON")
            .update(Topics.COMFORT, "21.000000")
        assertEquals(21.1f, s.roomTemp!!, 0.001f)
        assertEquals(19.0f, s.target!!, 0.001f)
        assertTrue(s.heatingOn)
        assertTrue(s.isHeating)
        assertFalse(s.flame!!)
        assertTrue(s.online!!)
        assertTrue(s.hotWater!!)
        assertEquals(21f, s.comfort!!, 0.001f)
    }

    @Test
    fun ignoresUnknownTopicsAndBadNumbers() {
        val s = ThermoState().update("thermostat/debug", "x").update(Topics.ROOM, "nan?")
        assertNull(s.roomTemp)
        assertEquals(ThermoState(), ThermoState().update("other/topic", "1"))
    }

    @Test
    fun offlineWillMessage() {
        assertFalse(ThermoState().update(Topics.STATUS, "offline").online!!)
    }

    @Test
    fun clampSnapsToHalfDegreesWithinLimits() {
        assertEquals(21.5f, Limits.clamp(21.4f), 0.0001f)
        assertEquals(21.0f, Limits.clamp(21.2f), 0.0001f)
        assertEquals(Limits.MIN, Limits.clamp(3f), 0.0001f)
        assertEquals(Limits.MAX, Limits.clamp(40f), 0.0001f)
    }
}
