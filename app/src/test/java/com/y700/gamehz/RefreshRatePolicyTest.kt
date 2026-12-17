package com.y700.gamehz

import com.y700.gamehz.ui.SettingHelpCatalog
import com.y700.gamehz.ui.SettingHelpId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RefreshRatePolicyTest {

    @Test
    fun disabledPolicyReturnsNullTarget() {
        val config = PolicyConfig(enabled = false)
        val state = DeviceGameState(isGameMode = true, gameHelperMode = 1, currentPeakHz = 60f)
        val decision = RefreshRatePolicy.resolveTarget(config, state)
        assertNull(decision.targetHz)
    }

    @Test
    fun nonGameStateTargetsNormalHz() {
        val config = PolicyConfig(enabled = true, normalHz = 60f, gameHz = 120f)
        val state = DeviceGameState(isGameMode = false, gameHelperMode = 2, currentPeakHz = 120f)
        val decision = RefreshRatePolicy.resolveTarget(config, state)
        assertEquals(60f, decision.targetHz)
    }

    @Test
    fun balancedAndBeastGameModesTargetGameHz() {
        val config = PolicyConfig(enabled = true, normalHz = 60f, gameHz = 144f)
        val balanced = DeviceGameState(
            isGameMode = true,
            gameHelperMode = RefreshRatePolicy.GAME_MODE_BALANCED,
            currentPeakHz = 60f
        )
        val beast = DeviceGameState(
            isGameMode = true,
            gameHelperMode = RefreshRatePolicy.GAME_MODE_BEAST,
            currentPeakHz = 60f
        )
        assertEquals(144f, RefreshRatePolicy.resolveTarget(config, balanced).targetHz)
        assertEquals(144f, RefreshRatePolicy.resolveTarget(config, beast).targetHz)
    }

    @Test
    fun powerSavingRespectsAllThreeBehaviors() {
        val state = DeviceGameState(
            isGameMode = true,
            gameHelperMode = RefreshRatePolicy.GAME_MODE_POWER_SAVING,
            currentPeakHz = 30f
        )

        val respect = PolicyConfig(
            enabled = true,
            powerSavingBehavior = PowerSavingBehavior.RESPECT_30HZ
        )
        assertNull(RefreshRatePolicy.resolveTarget(respect, state).targetHz)

        val override60 = PolicyConfig(
            enabled = true,
            powerSavingBehavior = PowerSavingBehavior.OVERRIDE_60HZ
        )
        assertEquals(60f, RefreshRatePolicy.resolveTarget(override60, state).targetHz)

        val override120 = PolicyConfig(
            enabled = true,
            powerSavingBehavior = PowerSavingBehavior.OVERRIDE_120HZ
        )
        assertEquals(120f, RefreshRatePolicy.resolveTarget(override120, state).targetHz)
    }

    @Test
    fun shouldWriteHonorsEpsilonTolerance() {
        assertTrue(RefreshRatePolicy.shouldWrite(null, 60f))
        assertFalse(RefreshRatePolicy.shouldWrite(60.000004f, 60f))
        assertFalse(RefreshRatePolicy.shouldWrite(120.00001f, 120f))
        assertTrue(RefreshRatePolicy.shouldWrite(60f, 120f))
        assertTrue(RefreshRatePolicy.shouldWrite(30f, 60f))
    }

    @Test
    fun shouldWriteDetectsMismatchBetweenPeakAndAllRates() {
        assertTrue(RefreshRatePolicy.shouldWrite(60f, 60f, currentAllRatesHz = 120f))
        assertTrue(RefreshRatePolicy.shouldWrite(60f, 60f, currentAllRatesHz = null))
        assertFalse(RefreshRatePolicy.shouldWrite(60.000004f, 60f, currentAllRatesHz = 60f))
    }

    @Test
    fun planWriteSkipsAllRatesWhenOnlyPeakWasOverwritten() {
        assertEquals(
            WritePlan(writeAllRates = false, writePeakRate = true),
            RefreshRatePolicy.planWrite(currentPeakHz = 60f, targetHz = 120f, currentAllRatesHz = 120f)
        )
        assertEquals(
            WritePlan(writeAllRates = true, writePeakRate = true),
            RefreshRatePolicy.planWrite(currentPeakHz = 60f, targetHz = 120f, currentAllRatesHz = 60f)
        )
        assertEquals(
            WritePlan(writeAllRates = false, writePeakRate = false),
            RefreshRatePolicy.planWrite(currentPeakHz = 120f, targetHz = 120f, currentAllRatesHz = 120f)
        )
    }

    @Test
    fun peakOnlyTriggerIgnoredDuringNormalGameModes() {
        assertTrue(
            RefreshRatePolicy.shouldIgnorePeakOnlyTrigger(
                DeviceGameState(true, RefreshRatePolicy.GAME_MODE_BALANCED, 60f, 120f)
            )
        )
        assertTrue(
            RefreshRatePolicy.shouldIgnorePeakOnlyTrigger(
                DeviceGameState(true, RefreshRatePolicy.GAME_MODE_BEAST, 60f, 120f)
            )
        )
        assertFalse(
            RefreshRatePolicy.shouldIgnorePeakOnlyTrigger(
                DeviceGameState(true, RefreshRatePolicy.GAME_MODE_POWER_SAVING, 30f, 120f)
            )
        )
        assertFalse(
            RefreshRatePolicy.shouldIgnorePeakOnlyTrigger(
                DeviceGameState(false, RefreshRatePolicy.GAME_MODE_BALANCED, 120f, 60f)
            )
        )
    }

    @Test
    fun parseGppAppListIgnoresCommentsAndBlankLines() {
        val raw = """
            #!
            # comment
              
            com.kurogame.wutheringwaves.global
              com.HoYoverse.Nap  
        """.trimIndent()
        val parsed = UltraHdPolicy.parseGppAppList(raw)
        assertEquals(setOf("com.kurogame.wutheringwaves.global", "com.HoYoverse.Nap"), parsed)
    }

    @Test
    fun parseFocusedPackageExtractsPackageName() {
        val line = "  mCurrentFocus=Window{5179861 u0 com.kurogame.wutheringwaves.global/com.epicgames.ue4.GameActivity}"
        assertEquals("com.kurogame.wutheringwaves.global", UltraHdPolicy.parseFocusedPackage(line))
        assertNull(UltraHdPolicy.parseFocusedPackage("mCurrentFocus=null"))
    }

    @Test
    fun ultraHdPolicyResolvesExpectedActions() {
        val gppList = setOf("com.kurogame.wutheringwaves.global")
        val gameState = DeviceGameState(
            isGameMode = true,
            gameHelperMode = RefreshRatePolicy.GAME_MODE_BALANCED,
            currentPeakHz = 120f
        )

        val disabled = UltraHdPolicy.resolve(
            PolicyConfig(enabled = true, ultraHdEnabled = false),
            gameState,
            "com.kurogame.wutheringwaves.global",
            gppList
        )
        assertEquals(UltraHdAction.NO_OP, disabled.action)

        val nonGame = UltraHdPolicy.resolve(
            PolicyConfig(enabled = true, ultraHdEnabled = true),
            gameState.copy(isGameMode = false),
            "com.kurogame.wutheringwaves.global",
            gppList
        )
        assertEquals(UltraHdAction.TURN_OFF, nonGame.action)

        val powerSaving = UltraHdPolicy.resolve(
            PolicyConfig(enabled = true, ultraHdEnabled = true),
            gameState.copy(gameHelperMode = RefreshRatePolicy.GAME_MODE_POWER_SAVING),
            "com.kurogame.wutheringwaves.global",
            gppList
        )
        assertEquals(UltraHdAction.TURN_OFF, powerSaving.action)

        val unsupported = UltraHdPolicy.resolve(
            PolicyConfig(enabled = true, ultraHdEnabled = true),
            gameState,
            "com.gryphline.endfield.gp",
            gppList
        )
        assertEquals(UltraHdAction.TURN_OFF, unsupported.action)

        val supported = UltraHdPolicy.resolve(
            PolicyConfig(enabled = true, ultraHdEnabled = true, ultraHdInterp = true, ultraHdUpscale = true),
            gameState,
            "com.kurogame.wutheringwaves.global",
            gppList
        )
        assertEquals(UltraHdAction.TURN_ON, supported.action)
        assertEquals("com.kurogame.wutheringwaves.global", supported.pkgName)
        assertEquals(1, supported.interpF)
        assertEquals(1, supported.upscaleF)
    }

    @Test
    fun parseGppAppListOrderedPreservesOrderAndDeduplicates() {
        val raw = """
            #!
            # header comment
            com.HoYoverse.Nap
            com.kurogame.wutheringwaves.global
            com.HoYoverse.Nap
            
            com.YoStarKR.Arknights
        """.trimIndent()
        val ordered = UltraHdPolicy.parseGppAppListOrdered(raw)
        assertEquals(
            listOf(
                "com.HoYoverse.Nap",
                "com.kurogame.wutheringwaves.global",
                "com.YoStarKR.Arknights"
            ),
            ordered
        )
    }

    @Test
    fun partitionGppGamesSeparatesInstalledAndRemainingGames() {
        val ordered = listOf(
            "com.tencent.ig",
            "com.kurogame.wutheringwaves.global",
            "com.HoYoverse.Nap",
            "com.miHoYo.Yuanshen"
        )
        val installed = listOf("com.kurogame.wutheringwaves.global", "com.HoYoverse.Nap", "com.other.app")
        val groups = UltraHdPolicy.partitionGppGames(ordered, installed)
        assertEquals(
            listOf("com.HoYoverse.Nap", "com.kurogame.wutheringwaves.global"),
            groups.installed
        )
        assertEquals(
            listOf("com.tencent.ig", "com.miHoYo.Yuanshen"),
            groups.others
        )
    }

    @Test
    fun themeModeDefaultsToDarkAndFormatsLabels() {
        assertEquals(AppThemeMode.DARK, PolicyConfig().themeMode)
        assertEquals("기기 설정", RefreshRatePolicy.formatThemeMode(AppThemeMode.SYSTEM))
        assertEquals("다크", RefreshRatePolicy.formatThemeMode(AppThemeMode.DARK))
        assertEquals("라이트", RefreshRatePolicy.formatThemeMode(AppThemeMode.LIGHT))
    }

    @Test
    fun settingHelpCatalogProvidesMemoForEverySettingId() {
        SettingHelpId.entries.forEach { id ->
            val memo = SettingHelpCatalog.get(id)
            assertEquals(id, memo.id)
            assertTrue(memo.title.isNotBlank())
            assertTrue(memo.summary.isNotBlank())
            assertTrue(memo.bullets.isNotEmpty())
        }
    }

    @Test
    fun themeChangeAloneDoesNotRequireMonitorServiceRefresh() {
        val base = PolicyConfig(enabled = true, themeMode = AppThemeMode.DARK)
        assertFalse(base.copy(themeMode = AppThemeMode.LIGHT).requiresMonitorServiceRefresh(base))
        assertTrue(base.copy(gameHz = 144f).requiresMonitorServiceRefresh(base))
        assertTrue(base.copy(restoreHz = 90f).requiresMonitorServiceRefresh(base))
        assertTrue(base.copy(powerStatusBarEnabled = true).requiresMonitorServiceRefresh(base))
        assertTrue(base.copy(powerRefreshIntervalSec = 6).requiresMonitorServiceRefresh(base))
    }

    @Test
    fun detectSystemRateClampFlagsSignificantGapOnly() {
        val clamped = DeviceGameState(
            isGameMode = true,
            gameHelperMode = RefreshRatePolicy.GAME_MODE_BALANCED,
            currentPeakHz = 60f,
            currentAllRatesHz = 144f
        )
        val notice = RefreshRatePolicy.detectSystemRateClamp(clamped)
        assertEquals("ZUX OS 제한 감지 (144Hz 설정 · 60Hz 적용)", notice)

        val matched = clamped.copy(currentPeakHz = 120f, currentAllRatesHz = 120f)
        assertNull(RefreshRatePolicy.detectSystemRateClamp(matched))

        val smallDiff = clamped.copy(currentPeakHz = 119.5f, currentAllRatesHz = 120f)
        assertNull(RefreshRatePolicy.detectSystemRateClamp(smallDiff))

        val missing = clamped.copy(currentAllRatesHz = null)
        assertNull(RefreshRatePolicy.detectSystemRateClamp(missing))
    }
}
