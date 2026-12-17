package com.y700.gamehz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PowerMonitorTest {
    private val delta = 0.001f

    @Test
    fun clampIntervalSec_clampsBelowMin() {
        assertEquals(2, PowerPolicy.clampIntervalSec(-5))
        assertEquals(2, PowerPolicy.clampIntervalSec(0))
        assertEquals(2, PowerPolicy.clampIntervalSec(1))
    }

    @Test
    fun clampIntervalSec_clampsAboveMax() {
        assertEquals(10, PowerPolicy.clampIntervalSec(11))
        assertEquals(10, PowerPolicy.clampIntervalSec(999))
    }

    @Test
    fun clampIntervalSec_keepsValidValues() {
        for (v in 2..10) {
            assertEquals(v, PowerPolicy.clampIntervalSec(v))
        }
    }

    @Test
    fun intervalOptions_matchesRange() {
        assertEquals(listOf(2, 3, 4, 5, 6, 7, 8, 9, 10), PowerPolicy.INTERVAL_OPTIONS)
    }

    @Test
    fun computeReading_dischargingPositiveCurrent() {
        val r = PowerPolicy.computeReading(387000, 3965, PowerPolicy.BATTERY_STATUS_DISCHARGING, 0)
        assertTrue(r.available)
        assertFalse(r.isCharging)
        assertFalse(r.isBypassOrIdle)
        assertEquals(387, r.currentMilliAmps)
        assertEquals(3965, r.voltageMilliVolts)
        assertEquals(1.5345f, r.watts, delta)
    }

    @Test
    fun computeReading_dischargingNegativeCurrent() {
        val r = PowerPolicy.computeReading(-387000, 3965, PowerPolicy.BATTERY_STATUS_DISCHARGING, 0)
        assertTrue(r.available)
        assertFalse(r.isCharging)
        assertFalse(r.isBypassOrIdle)
        assertEquals(387, r.currentMilliAmps)
        assertEquals(1.5345f, r.watts, delta)
    }

    @Test
    fun computeReading_charging() {
        val r = PowerPolicy.computeReading(4500000, 4100, PowerPolicy.BATTERY_STATUS_CHARGING, 2)
        assertTrue(r.available)
        assertTrue(r.isCharging)
        assertFalse(r.isBypassOrIdle)
        assertEquals(4500, r.currentMilliAmps)
        assertEquals(18.45f, r.watts, delta)
        assertEquals(PowerVisualState.CHARGING, PowerPolicy.visualState(r))
        assertEquals("+18", PowerPolicy.formatStatusBarText(r))
        assertEquals(0xFF34C759.toInt(), PowerPolicy.accentColorArgb(PowerVisualState.CHARGING))
    }

    @Test
    fun computeReading_bypassOrIdle() {
        val r = PowerPolicy.computeReading(0, 4000, PowerPolicy.BATTERY_STATUS_NOT_CHARGING, 1)
        assertTrue(r.available)
        assertFalse(r.isCharging)
        assertTrue(r.isBypassOrIdle)
        assertEquals(0, r.currentMilliAmps)
        assertEquals(PowerVisualState.BYPASS, PowerPolicy.visualState(r))
        assertEquals("BYPASS", PowerPolicy.formatStatusBarText(r))
        assertEquals(0xFF34C759.toInt(), PowerPolicy.accentColorArgb(PowerVisualState.BYPASS))
        assertTrue(PowerPolicy.formatInlineSummary(r).contains("바이패스 대기"))
    }

    @Test
    fun computeReading_invalidCurrent() {
        val r = PowerPolicy.computeReading(Int.MIN_VALUE, 3900, PowerPolicy.BATTERY_STATUS_DISCHARGING, 0)
        assertFalse(r.available)
        assertEquals(0f, r.watts, delta)
        assertEquals(0, r.currentMilliAmps)
        assertEquals(0, r.voltageMilliVolts)
        assertEquals(PowerVisualState.UNAVAILABLE, PowerPolicy.visualState(r))
        assertEquals("--", PowerPolicy.formatStatusBarText(r))
        assertEquals("측정 대기 중", PowerPolicy.formatInlineSummary(r))
    }

    @Test
    fun computeReading_invalidVoltage() {
        val zero = PowerPolicy.computeReading(1000, 0, PowerPolicy.BATTERY_STATUS_DISCHARGING, 0)
        assertFalse(zero.available)
        val negative = PowerPolicy.computeReading(1000, -1, PowerPolicy.BATTERY_STATUS_DISCHARGING, 0)
        assertFalse(negative.available)
        assertEquals("--", PowerPolicy.formatStatusBarText(zero))
        assertEquals("측정 대기 중", PowerPolicy.formatInlineSummary(negative))
    }

    @Test
    fun formatStatusBarText_signedWattsWithoutUnit() {
        val discharging = PowerPolicy.computeReading(387000, 3965, PowerPolicy.BATTERY_STATUS_DISCHARGING, 0)
        assertEquals(PowerVisualState.DISCHARGING, PowerPolicy.visualState(discharging))
        assertEquals(0xFFFF453A.toInt(), PowerPolicy.accentColorArgb(PowerVisualState.DISCHARGING))
        assertEquals("-1.5", PowerPolicy.formatStatusBarText(discharging))

        val smallCharge = PowerPolicy.computeReading(1500000, 4000, PowerPolicy.BATTERY_STATUS_CHARGING, 2)
        assertEquals("+6.0", PowerPolicy.formatStatusBarText(smallCharge))

        val highDischarge = PowerPolicy.computeReading(3000000, 4000, PowerPolicy.BATTERY_STATUS_DISCHARGING, 0)
        assertEquals("-12", PowerPolicy.formatStatusBarText(highDischarge))

        val highCharge = PowerPolicy.computeReading(25000000, 4200, PowerPolicy.BATTERY_STATUS_CHARGING, 2)
        assertTrue(highCharge.watts >= 100f)
        assertEquals("+105", PowerPolicy.formatStatusBarText(highCharge))
    }

    @Test
    fun formatIconKey_joinsStateAndText() {
        val charging = PowerPolicy.computeReading(4500000, 4100, PowerPolicy.BATTERY_STATUS_CHARGING, 2)
        assertEquals("CHARGING|+18", PowerPolicy.formatIconKey(charging))
        val idle = PowerPolicy.computeReading(0, 4000, PowerPolicy.BATTERY_STATUS_NOT_CHARGING, 1)
        assertEquals("BYPASS|BYPASS", PowerPolicy.formatIconKey(idle))
        val discharging = PowerPolicy.computeReading(387000, 3965, PowerPolicy.BATTERY_STATUS_DISCHARGING, 0)
        assertEquals("DISCHARGING|-1.5", PowerPolicy.formatIconKey(discharging))
        val invalid = PowerPolicy.computeReading(Int.MIN_VALUE, 0, PowerPolicy.BATTERY_STATUS_FULL, 0)
        assertEquals("UNAVAILABLE|--", PowerPolicy.formatIconKey(invalid))
    }
}
