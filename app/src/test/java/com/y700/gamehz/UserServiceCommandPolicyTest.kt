package com.y700.gamehz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UserServiceCommandPolicyTest {

    @Test
    fun focusDumpsysCommandsAreCorrect() {
        assertEquals(listOf("dumpsys", "window", "displays"), UserServiceCommandPolicy.PRIMARY_FOCUS_DUMPSYS_CMD)
        assertEquals(listOf("dumpsys", "window"), UserServiceCommandPolicy.FALLBACK_FOCUS_DUMPSYS_CMD)
    }

    @Test
    fun buildSettingsCommandEmptyReturnsEmptyList() {
        assertEquals(emptyList<String>(), UserServiceCommandPolicy.buildSettingsCommand(emptyList()))
    }

    @Test
    fun buildSettingsCommandSingleWriteUsesDirectArgs() {
        val cmd = UserServiceCommandPolicy.buildSettingsCommand(
            listOf(SettingWrite("system", "peak_refresh_rate", "120"))
        )
        assertEquals(listOf("settings", "put", "system", "peak_refresh_rate", "120"), cmd)
    }

    @Test
    fun buildSettingsCommandTwoWritesUsesShCJoined() {
        val cmd = UserServiceCommandPolicy.buildSettingsCommand(
            listOf(
                SettingWrite("system", "key_all_rates", "120"),
                SettingWrite("system", "peak_refresh_rate", "120")
            )
        )
        assertEquals(
            listOf(
                "sh",
                "-c",
                "settings put system key_all_rates 120 && settings put system peak_refresh_rate 120"
            ),
            cmd
        )
    }

    @Test
    fun validateWriteRejectsUnsafeNamespace() {
        val err = UserServiceCommandPolicy.validateWrite(SettingWrite("custom", "key", "1"))
        assertNotNull(err)
        assertTrue(err!!.contains("namespace"))
    }

    @Test
    fun validateWriteAcceptsAllowedNamespaces() {
        for (ns in listOf("system", "global", "secure")) {
            assertNull(UserServiceCommandPolicy.validateWrite(SettingWrite(ns, "some_key", "120")))
        }
    }

    @Test
    fun validateWriteRejectsUnsafeKeys() {
        assertNotNull(UserServiceCommandPolicy.validateWrite(SettingWrite("system", "key;rm", "1")))
        assertNotNull(UserServiceCommandPolicy.validateWrite(SettingWrite("system", "key key", "1")))
        assertNotNull(UserServiceCommandPolicy.validateWrite(SettingWrite("system", "key|id", "1")))
    }

    @Test
    fun validateWriteRejectsUnsafeValues() {
        assertNotNull(UserServiceCommandPolicy.validateWrite(SettingWrite("system", "key", "1;2")))
        assertNotNull(UserServiceCommandPolicy.validateWrite(SettingWrite("system", "key", "$(id)")))
        assertNotNull(UserServiceCommandPolicy.validateWrite(SettingWrite("system", "key", "1 2")))
    }

    @Test(expected = IllegalArgumentException::class)
    fun buildSettingsCommandThrowsOnUnsafeNamespace() {
        UserServiceCommandPolicy.buildSettingsCommand(listOf(SettingWrite("custom", "key", "1")))
    }

    @Test(expected = IllegalArgumentException::class)
    fun buildSettingsCommandThrowsOnUnsafeKey() {
        UserServiceCommandPolicy.buildSettingsCommand(listOf(SettingWrite("system", "key;id", "1")))
    }

    @Test(expected = IllegalArgumentException::class)
    fun buildSettingsCommandThrowsOnUnsafeValue() {
        UserServiceCommandPolicy.buildSettingsCommand(listOf(SettingWrite("system", "key", "$(id)")))
    }

    @Test
    fun buildRefreshRateWritesBothTrue() {
        val writes = UserServiceCommandPolicy.buildRefreshRateWrites("120", true, true)
        assertEquals(2, writes.size)
        assertEquals("key_all_rates", writes[0].key)
        assertEquals("peak_refresh_rate", writes[1].key)
        assertEquals("120", writes[0].value)
        assertEquals("120", writes[1].value)
        assertEquals("system", writes[0].namespace)
        assertEquals("system", writes[1].namespace)
    }

    @Test
    fun buildRefreshRateWritesOnlyAllRates() {
        val writes = UserServiceCommandPolicy.buildRefreshRateWrites("60", true, false)
        assertEquals(listOf(SettingWrite("system", "key_all_rates", "60")), writes)
    }

    @Test
    fun buildRefreshRateWritesOnlyPeakRate() {
        val writes = UserServiceCommandPolicy.buildRefreshRateWrites("90", false, true)
        assertEquals(listOf(SettingWrite("system", "peak_refresh_rate", "90")), writes)
    }

    @Test
    fun buildRefreshRateWritesNone() {
        assertEquals(emptyList<SettingWrite>(), UserServiceCommandPolicy.buildRefreshRateWrites("120", false, false))
    }

    @Test
    fun buildUltraHdSwitchWritesInterpOnly() {
        val writes = UserServiceCommandPolicy.buildUltraHdSwitchWrites(true, 2, 0)
        assertEquals(2, writes.size)
        assertEquals("global", writes[0].namespace)
        assertEquals("key_game_assistant_switch_interpf", writes[0].key)
        assertEquals("1", writes[0].value)
        assertEquals("key_game_assistant_switch_upscalef", writes[1].key)
        assertEquals("0", writes[1].value)
    }

    @Test
    fun buildUltraHdSwitchWritesUpscaleOnly() {
        val writes = UserServiceCommandPolicy.buildUltraHdSwitchWrites(true, 0, 1)
        assertEquals("0", writes[0].value)
        assertEquals("1", writes[1].value)
    }

    @Test
    fun buildUltraHdSwitchWritesDisabled() {
        val writes = UserServiceCommandPolicy.buildUltraHdSwitchWrites(false, 1, 1)
        assertEquals("0", writes[0].value)
        assertEquals("0", writes[1].value)
    }

    @Test
    fun parseFocusedPackageRealDumpsysLine() {
        val raw = " mCurrentFocus=Window{39ff7dd u0 com.y700.gamehz/com.y700.gamehz.MainActivity}"
        assertEquals("com.y700.gamehz", UltraHdPolicy.parseFocusedPackage(raw))
    }

    @Test
    fun parseFocusedPackageMultiUser() {
        val raw = "  mCurrentFocus=Window{a1b2c3 u10 com.example.game/com.example.game.MainActivity}"
        assertEquals("com.example.game", UltraHdPolicy.parseFocusedPackage(raw))
    }

    @Test
    fun parseFocusedPackageNullFocus() {
        assertNull(UltraHdPolicy.parseFocusedPackage(" mCurrentFocus=null"))
    }

    @Test
    fun parseFocusedPackageBlankOrNull() {
        assertNull(UltraHdPolicy.parseFocusedPackage(""))
        assertNull(UltraHdPolicy.parseFocusedPackage("   "))
        assertNull(UltraHdPolicy.parseFocusedPackage(null))
    }
}
