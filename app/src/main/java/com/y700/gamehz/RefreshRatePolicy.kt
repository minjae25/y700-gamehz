package com.y700.gamehz

import kotlin.math.abs

enum class PowerSavingBehavior {
    RESPECT_30HZ,
    OVERRIDE_60HZ,
    OVERRIDE_120HZ
}

enum class AppThemeMode {
    SYSTEM,
    DARK,
    LIGHT
}

data class PolicyConfig(
    val enabled: Boolean = false,
    val normalHz: Float = 60f,
    val gameHz: Float = 120f,
    val powerSavingBehavior: PowerSavingBehavior = PowerSavingBehavior.OVERRIDE_60HZ,
    val restoreHz: Float = 120f,
    val ultraHdEnabled: Boolean = false,
    val ultraHdInterp: Boolean = true,
    val ultraHdUpscale: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val powerStatusBarEnabled: Boolean = false,
    val powerRefreshIntervalSec: Int = PowerPolicy.DEFAULT_INTERVAL_SEC
) {
    fun requiresMonitorServiceRefresh(previous: PolicyConfig): Boolean =
        enabled != previous.enabled ||
            normalHz != previous.normalHz ||
            gameHz != previous.gameHz ||
            powerSavingBehavior != previous.powerSavingBehavior ||
            restoreHz != previous.restoreHz ||
            ultraHdEnabled != previous.ultraHdEnabled ||
            ultraHdInterp != previous.ultraHdInterp ||
            ultraHdUpscale != previous.ultraHdUpscale ||
            powerStatusBarEnabled != previous.powerStatusBarEnabled ||
            powerRefreshIntervalSec != previous.powerRefreshIntervalSec
}

data class DeviceGameState(
    val isGameMode: Boolean,
    val gameHelperMode: Int,
    val currentPeakHz: Float?,
    val currentAllRatesHz: Float? = null
)

data class PolicyDecision(
    val targetHz: Float?,
    val reason: String
)

data class WritePlan(
    val writeAllRates: Boolean,
    val writePeakRate: Boolean
) {
    val anyWrite: Boolean get() = writeAllRates || writePeakRate
}

/**
 * Pure decision logic mapping ZUX OS game-assistant state to target peak refresh rate.
 */
object RefreshRatePolicy {
    const val GAME_MODE_BALANCED = 1
    const val GAME_MODE_BEAST = 2
    const val GAME_MODE_POWER_SAVING = 4
    private const val EPSILON_HZ = 0.5f

    fun resolveTarget(config: PolicyConfig, state: DeviceGameState): PolicyDecision {
        if (!config.enabled) {
            return PolicyDecision(targetHz = null, reason = "자동 제어 비활성화")
        }

        if (!state.isGameMode) {
            return PolicyDecision(
                targetHz = config.normalHz,
                reason = "평상시 (${config.normalHz.toInt()}Hz 유지)"
            )
        }

        if (state.gameHelperMode == GAME_MODE_POWER_SAVING) {
            return when (config.powerSavingBehavior) {
                PowerSavingBehavior.RESPECT_30HZ -> PolicyDecision(
                    targetHz = null,
                    reason = "게임 절전 모드 (시스템 30Hz 유지)"
                )
                PowerSavingBehavior.OVERRIDE_60HZ -> PolicyDecision(
                    targetHz = 60f,
                    reason = "게임 절전 모드 (저클럭 + 60Hz)"
                )
                PowerSavingBehavior.OVERRIDE_120HZ -> PolicyDecision(
                    targetHz = 120f,
                    reason = "게임 절전 모드 (저클럭 + 120Hz)"
                )
            }
        }

        val modeName = formatGameHelperMode(state.gameHelperMode)
        return PolicyDecision(
            targetHz = config.gameHz,
            reason = "게임 $modeName (${config.gameHz.toInt()}Hz 적용)"
        )
    }

    fun planWrite(
        currentPeakHz: Float?,
        targetHz: Float,
        currentAllRatesHz: Float? = currentPeakHz
    ): WritePlan {
        val needAllRates = currentAllRatesHz == null || abs(currentAllRatesHz - targetHz) >= EPSILON_HZ
        val needPeak = currentPeakHz == null || abs(currentPeakHz - targetHz) >= EPSILON_HZ
        return WritePlan(writeAllRates = needAllRates, writePeakRate = needPeak)
    }

    fun shouldWrite(
        currentPeakHz: Float?,
        targetHz: Float,
        currentAllRatesHz: Float? = currentPeakHz
    ): Boolean = planWrite(currentPeakHz, targetHz, currentAllRatesHz).anyWrite

    fun shouldIgnorePeakOnlyTrigger(state: DeviceGameState): Boolean =
        state.isGameMode && state.gameHelperMode != GAME_MODE_POWER_SAVING

    fun detectSystemRateClamp(state: DeviceGameState): String? {
        val allRates = state.currentAllRatesHz ?: return null
        val peak = state.currentPeakHz ?: return null
        if (allRates - peak < 10f) return null
        return "ZUX OS 제한 감지 (${allRates.toInt()}Hz 설정 · ${peak.toInt()}Hz 적용)"
    }

    fun formatGameHelperMode(gameHelperMode: Int): String = when (gameHelperMode) {
        GAME_MODE_BALANCED -> "균형 모드"
        GAME_MODE_BEAST -> "야수 모드"
        GAME_MODE_POWER_SAVING -> "절전 모드"
        else -> "모드($gameHelperMode)"
    }

    fun formatThemeMode(mode: AppThemeMode): String = when (mode) {
        AppThemeMode.SYSTEM -> "기기 설정"
        AppThemeMode.DARK -> "다크"
        AppThemeMode.LIGHT -> "라이트"
    }
}

enum class UltraHdAction {
    NO_OP,
    TURN_ON,
    TURN_OFF
}

data class UltraHdDecision(
    val action: UltraHdAction,
    val pkgName: String = "",
    val upscaleF: Int = 0,
    val interpF: Int = 0,
    val baseFPS: Int = 60,
    val reason: String
)

data class GppGameGroups(
    val installed: List<String>,
    val others: List<String>
)

/**
 * Pure decision logic for Ultra HD Vision (lenovosr / GPP) auto-activation on supported games.
 */
object UltraHdPolicy {
    private val FOCUS_PKG_REGEX = Regex("""u\d+\s+([a-zA-Z0-9._]+)/""")

    fun parseGppAppListOrdered(raw: String): List<String> = raw.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") }
        .distinct()
        .toList()

    fun parseGppAppList(raw: String): Set<String> = parseGppAppListOrdered(raw).toSet()

    fun partitionGppGames(
        orderedGppList: List<String>,
        installedPackages: Collection<String>
    ): GppGameGroups {
        val installedSet = installedPackages.toHashSet()
        val installed = orderedGppList.filter { it in installedSet }.distinct().sorted()
        val others = orderedGppList.filter { it !in installedSet }
        return GppGameGroups(installed = installed, others = others)
    }

    fun parseFocusedPackage(dumpsysLine: String?): String? {
        if (dumpsysLine.isNullOrBlank()) return null
        return FOCUS_PKG_REGEX.find(dumpsysLine)?.groupValues?.getOrNull(1)
    }

    fun resolve(
        config: PolicyConfig,
        state: DeviceGameState,
        foregroundPkg: String?,
        gppAppList: Set<String>
    ): UltraHdDecision {
        if (!config.enabled || !config.ultraHdEnabled) {
            return UltraHdDecision(
                action = UltraHdAction.NO_OP,
                reason = "Ultra HD Vision 자동 적용 꺼짐"
            )
        }
        if (!config.ultraHdInterp && !config.ultraHdUpscale) {
            return UltraHdDecision(
                action = UltraHdAction.TURN_OFF,
                reason = "보간·업스케일 모두 꺼짐"
            )
        }
        if (!state.isGameMode) {
            return UltraHdDecision(
                action = UltraHdAction.TURN_OFF,
                reason = "평상시 (Ultra HD OFF)"
            )
        }
        if (state.gameHelperMode == RefreshRatePolicy.GAME_MODE_POWER_SAVING) {
            return UltraHdDecision(
                action = UltraHdAction.TURN_OFF,
                reason = "게임 절전 모드 (Ultra HD OFF)"
            )
        }
        if (foregroundPkg.isNullOrBlank() || foregroundPkg !in gppAppList) {
            return UltraHdDecision(
                action = UltraHdAction.TURN_OFF,
                reason = "GPP 미지원 앱 (${foregroundPkg ?: "알 수 없음"})"
            )
        }
        val upscaleF = if (config.ultraHdUpscale) 1 else 0
        val interpF = if (config.ultraHdInterp) 1 else 0
        return UltraHdDecision(
            action = UltraHdAction.TURN_ON,
            pkgName = foregroundPkg,
            upscaleF = upscaleF,
            interpF = interpF,
            baseFPS = 60,
            reason = "Ultra HD 적용 ($foregroundPkg)"
        )
    }
}
