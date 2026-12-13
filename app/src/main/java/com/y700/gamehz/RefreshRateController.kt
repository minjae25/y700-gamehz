package com.y700.gamehz

import android.content.ContentResolver
import android.content.Context
import android.provider.Settings

data class ApplyResult(
    val success: Boolean,
    val errorMessage: String? = null
)

/**
 * Reads ZUX OS game-mode and refresh-rate system settings.
 */
object RefreshRateController {
    const val KEY_IS_GAME_MODE = "is_game_mode"
    const val KEY_GAME_HELPER_MODE = "game_helper_game_mode"
    const val KEY_PEAK_REFRESH_RATE = "peak_refresh_rate"
    const val KEY_ALL_RATES = "key_all_rates"

    fun readDeviceState(context: Context): DeviceGameState {
        val resolver = context.contentResolver
        val isGameMode = Settings.System.getInt(resolver, KEY_IS_GAME_MODE, 0) == 1
        val gameHelperMode = Settings.Global.getInt(
            resolver,
            KEY_GAME_HELPER_MODE,
            RefreshRatePolicy.GAME_MODE_BALANCED
        )
        return DeviceGameState(
            isGameMode = isGameMode,
            gameHelperMode = gameHelperMode,
            currentPeakHz = readSystemFloatOrNull(resolver, KEY_PEAK_REFRESH_RATE),
            currentAllRatesHz = readSystemFloatOrNull(resolver, KEY_ALL_RATES)
        )
    }

    private fun readSystemFloatOrNull(resolver: ContentResolver, key: String): Float? = try {
        Settings.System.getFloat(resolver, key)
    } catch (_: Settings.SettingNotFoundException) {
        null
    }
}
