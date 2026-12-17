package com.y700.gamehz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameProfileTest {

    private fun baseConfig() = PolicyConfig(
        gameHz = 120f,
        ultraHdEnabled = false,
        ultraHdInterp = false,
        ultraHdUpscale = true
    )

    // 1. isDefault
    @Test
    fun isDefault_trueWhenAllFieldsUnset() {
        assertTrue(GameProfile("com.a").isDefault())
        assertTrue(
            GameProfile(
                packageName = "com.a",
                gameHz = null,
                ultraHdMode = GameUltraHdMode.INHERIT,
                ultraHdInterp = null,
                ultraHdUpscale = null
            ).isDefault()
        )
    }

    @Test
    fun isDefault_falseWhenAnySingleFieldSet() {
        assertFalse(GameProfile("com.a", gameHz = 144f).isDefault())
        assertFalse(GameProfile("com.a", ultraHdMode = GameUltraHdMode.FORCE_ON).isDefault())
        assertFalse(GameProfile("com.a", ultraHdMode = GameUltraHdMode.FORCE_OFF).isDefault())
        assertFalse(GameProfile("com.a", ultraHdInterp = true).isDefault())
        assertFalse(GameProfile("com.a", ultraHdInterp = false).isDefault())
        assertFalse(GameProfile("com.a", ultraHdUpscale = true).isDefault())
        assertFalse(GameProfile("com.a", ultraHdUpscale = false).isDefault())
    }

    // 2. encode/decode round-trip
    @Test
    fun encodeDecode_roundTripSortedAndSkipsInvalid() {
        val profiles = mapOf(
            "com.zeta" to GameProfile("com.zeta", gameHz = 165f),
            "com.alpha" to GameProfile(
                "com.alpha",
                gameHz = 144f,
                ultraHdMode = GameUltraHdMode.FORCE_ON,
                ultraHdInterp = true,
                ultraHdUpscale = false
            ),
            "com.mid" to GameProfile("com.mid", ultraHdMode = GameUltraHdMode.FORCE_OFF),
            "com.default" to GameProfile("com.default"),
            "   " to GameProfile("   ", gameHz = 120f)
        )

        val encoded = GameProfileCodec.encode(profiles)
        val lines = encoded.split("\n")
        assertEquals(3, lines.size)
        assertEquals("com.alpha", lines[0].substringBefore('|'))
        assertEquals("com.mid", lines[1].substringBefore('|'))
        assertEquals("com.zeta", lines[2].substringBefore('|'))

        val decoded = GameProfileCodec.decode(encoded)
        assertEquals(3, decoded.size)
        assertEquals(listOf("com.alpha", "com.mid", "com.zeta"), decoded.keys.toList())
        assertEquals(144f, decoded.getValue("com.alpha").gameHz!!)
        assertEquals(GameUltraHdMode.FORCE_ON, decoded.getValue("com.alpha").ultraHdMode)
        assertEquals(true, decoded.getValue("com.alpha").ultraHdInterp)
        assertEquals(false, decoded.getValue("com.alpha").ultraHdUpscale)
        assertEquals(null, decoded.getValue("com.mid").gameHz)
        assertEquals(GameUltraHdMode.FORCE_OFF, decoded.getValue("com.mid").ultraHdMode)
        assertEquals(165f, decoded.getValue("com.zeta").gameHz!!)
        assertFalse(decoded.containsKey("com.default"))
    }

    @Test
    fun encodeDecode_roundTripPreservesFalseBooleans() {
        val profiles = mapOf(
            "com.a" to GameProfile("com.a", ultraHdInterp = false, ultraHdUpscale = false)
        )
        val decoded = GameProfileCodec.decode(GameProfileCodec.encode(profiles))
        assertEquals(false, decoded.getValue("com.a").ultraHdInterp)
        assertEquals(false, decoded.getValue("com.a").ultraHdUpscale)
    }

    // 3. decode malformed handling
    @Test
    fun decode_ignoresMalformedLines() {
        val raw = buildString {
            appendLine("com.good|144|INHERIT|-|-")
            appendLine("com.fourparts|144|INHERIT|-")
            appendLine("com.six|144|INHERIT|-|-|extra")
            appendLine("com.bad pkg|144|INHERIT|-|-")
            appendLine("com.bad!|144|INHERIT|-|-")
            appendLine("|144|INHERIT|-|-")
            appendLine("com.badhz|77|INHERIT|-|-")
            appendLine("com.badhz2|abc|INHERIT|-|-")
            appendLine("")
            appendLine("   ")
        }
        val decoded = GameProfileCodec.decode(raw)
        assertEquals(listOf("com.good"), decoded.keys.toList())
    }

    @Test
    fun decode_unknownModeBecomesInheritAndDefaultSkipped() {
        val raw = "com.unknownmode|144|SOMETHING_ELSE|-|-"
        val decoded = GameProfileCodec.decode(raw)
        assertEquals(1, decoded.size)
        val parsed = decoded["com.unknownmode"]!!
        assertEquals(144f, parsed.gameHz!!, 0.01f)
        assertEquals(GameUltraHdMode.INHERIT, parsed.ultraHdMode)

        val raw2 = "com.unknownmode2|-|SOMETHING_ELSE|-|-"
        val decoded2 = GameProfileCodec.decode(raw2)
        assertTrue(decoded2.isEmpty())
    }

    // 4. effectiveConfig base passthrough
    @Test
    fun effectiveConfig_baseUnchangedWhenNoForeground() {
        val base = baseConfig()
        val profiles = mapOf("com.a" to GameProfile("com.a", gameHz = 165f))
        assertEquals(base, GameProfilePolicy.effectiveConfig(base, null, profiles))
        assertEquals(base, GameProfilePolicy.effectiveConfig(base, "", profiles))
        assertEquals(base, GameProfilePolicy.effectiveConfig(base, "   ", profiles))
    }

    @Test
    fun effectiveConfig_baseUnchangedWhenNoProfile() {
        val base = baseConfig()
        val profiles = mapOf("com.a" to GameProfile("com.a", gameHz = 165f))
        assertEquals(base, GameProfilePolicy.effectiveConfig(base, "com.other", profiles))
        assertEquals(base, GameProfilePolicy.effectiveConfig(base, "com.a", emptyMap()))
    }

    // 5. effectiveConfig overrides
    @Test
    fun effectiveConfig_overridesGameHz() {
        val base = baseConfig()
        val profiles = mapOf("com.a" to GameProfile("com.a", gameHz = 165f))
        val result = GameProfilePolicy.effectiveConfig(base, "com.a", profiles)
        assertEquals(165f, result.gameHz, 0.01f)
        assertEquals(base.ultraHdEnabled, result.ultraHdEnabled)
        assertEquals(base.ultraHdInterp, result.ultraHdInterp)
        assertEquals(base.ultraHdUpscale, result.ultraHdUpscale)
    }

    @Test
    fun effectiveConfig_forceOnOverridesBaseFalse() {
        val base = baseConfig()
        assertFalse(base.ultraHdEnabled)
        val profiles = mapOf(
            "com.a" to GameProfile("com.a", ultraHdMode = GameUltraHdMode.FORCE_ON)
        )
        val result = GameProfilePolicy.effectiveConfig(base, "com.a", profiles)
        assertTrue(result.ultraHdEnabled)
    }

    @Test
    fun effectiveConfig_forceOffOverridesBaseTrue() {
        val base = baseConfig().copy(ultraHdEnabled = true)
        val profiles = mapOf(
            "com.a" to GameProfile("com.a", ultraHdMode = GameUltraHdMode.FORCE_OFF)
        )
        val result = GameProfilePolicy.effectiveConfig(base, "com.a", profiles)
        assertFalse(result.ultraHdEnabled)
    }

    @Test
    fun effectiveConfig_overridesInterpAndUpscaleIndependently() {
        val base = baseConfig().copy(ultraHdEnabled = true, ultraHdInterp = true, ultraHdUpscale = false)
        val profiles = mapOf(
            "com.a" to GameProfile("com.a", ultraHdInterp = false, ultraHdUpscale = true)
        )
        val result = GameProfilePolicy.effectiveConfig(base, "com.a", profiles)
        assertTrue(result.ultraHdEnabled)
        assertFalse(result.ultraHdInterp)
        assertTrue(result.ultraHdUpscale)
    }

    @Test
    fun formatSummary_formatsDefaultAndCustomProfiles() {
        assertEquals("기본값 사용", GameProfilePolicy.formatSummary(GameProfile("com.a")))
        val custom = GameProfile(
            packageName = "com.a",
            gameHz = 144f,
            ultraHdMode = GameUltraHdMode.FORCE_OFF,
            ultraHdInterp = false
        )
        assertEquals("144Hz · Ultra HD 강제 OFF · 보간 OFF", GameProfilePolicy.formatSummary(custom))
    }
}
