package com.y700.gamehz

import android.content.Context
import android.content.SharedPreferences

/**
 * SharedPreferences persistence for GameHz configuration and last status message.
 */
object PrefsStore {
    private const val PREFS_NAME = "gamehz_prefs"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_NORMAL_HZ = "normal_hz"
    private const val KEY_GAME_HZ = "game_hz"
    private const val KEY_POWER_SAVING_BEHAVIOR = "power_saving_behavior"
    private const val KEY_RESTORE_HZ = "restore_hz"
    private const val KEY_LAST_STATUS = "last_status"
    private const val KEY_ULTRA_HD_ENABLED = "ultra_hd_enabled"
    private const val KEY_ULTRA_HD_INTERP = "ultra_hd_interp"
    private const val KEY_ULTRA_HD_UPSCALE = "ultra_hd_upscale"
    private const val KEY_LAST_ULTRA_HD_STATUS = "last_ultra_hd_status"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_POWER_STATUS_BAR_ENABLED = "power_status_bar_enabled"
    private const val KEY_POWER_REFRESH_INTERVAL_SEC = "power_refresh_interval_sec"
    private const val KEY_LAST_POWER_SUMMARY = "last_power_summary"
    private const val KEY_GAME_PROFILES = "game_profiles_v1"

    fun loadConfig(context: Context): PolicyConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val behaviorName = prefs.getString(
            KEY_POWER_SAVING_BEHAVIOR,
            PowerSavingBehavior.OVERRIDE_60HZ.name
        )
        val behavior = runCatching {
            PowerSavingBehavior.valueOf(behaviorName ?: PowerSavingBehavior.OVERRIDE_60HZ.name)
        }.getOrDefault(PowerSavingBehavior.OVERRIDE_60HZ)
        val themeName = prefs.getString(KEY_THEME_MODE, AppThemeMode.DARK.name)
        val themeMode = runCatching {
            AppThemeMode.valueOf(themeName ?: AppThemeMode.DARK.name)
        }.getOrDefault(AppThemeMode.DARK)

        return PolicyConfig(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            normalHz = prefs.getFloat(KEY_NORMAL_HZ, 60f),
            gameHz = prefs.getFloat(KEY_GAME_HZ, 120f),
            powerSavingBehavior = behavior,
            restoreHz = prefs.getFloat(KEY_RESTORE_HZ, 120f),
            ultraHdEnabled = prefs.getBoolean(KEY_ULTRA_HD_ENABLED, false),
            ultraHdInterp = prefs.getBoolean(KEY_ULTRA_HD_INTERP, true),
            ultraHdUpscale = prefs.getBoolean(KEY_ULTRA_HD_UPSCALE, false),
            themeMode = themeMode,
            powerStatusBarEnabled = prefs.getBoolean(KEY_POWER_STATUS_BAR_ENABLED, false),
            powerRefreshIntervalSec = PowerPolicy.clampIntervalSec(
                prefs.getInt(KEY_POWER_REFRESH_INTERVAL_SEC, PowerPolicy.DEFAULT_INTERVAL_SEC)
            )
        )
    }

    fun saveConfig(context: Context, config: PolicyConfig) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, config.enabled)
            .putFloat(KEY_NORMAL_HZ, config.normalHz)
            .putFloat(KEY_GAME_HZ, config.gameHz)
            .putString(KEY_POWER_SAVING_BEHAVIOR, config.powerSavingBehavior.name)
            .putFloat(KEY_RESTORE_HZ, config.restoreHz)
            .putBoolean(KEY_ULTRA_HD_ENABLED, config.ultraHdEnabled)
            .putBoolean(KEY_ULTRA_HD_INTERP, config.ultraHdInterp)
            .putBoolean(KEY_ULTRA_HD_UPSCALE, config.ultraHdUpscale)
            .putString(KEY_THEME_MODE, config.themeMode.name)
            .putBoolean(KEY_POWER_STATUS_BAR_ENABLED, config.powerStatusBarEnabled)
            .putInt(
                KEY_POWER_REFRESH_INTERVAL_SEC,
                PowerPolicy.clampIntervalSec(config.powerRefreshIntervalSec)
            )
            .apply()
    }

    fun setEnabled(context: Context, enabled: Boolean): PolicyConfig {
        val updated = loadConfig(context).copy(enabled = enabled)
        saveConfig(context, updated)
        return updated
    }

    fun loadLastStatus(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_LAST_STATUS, "대기 중") ?: "대기 중"
    }

    fun saveLastStatus(context: Context, status: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_STATUS, status)
            .apply()
    }

    fun loadLastUltraHdStatus(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_LAST_ULTRA_HD_STATUS, "꺼짐") ?: "꺼짐"
    }

    fun saveLastUltraHdStatus(context: Context, status: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_ULTRA_HD_STATUS, status)
            .apply()
    }

    fun loadLastPowerSummary(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_LAST_POWER_SUMMARY, "꺼짐") ?: "꺼짐"
    }

    fun saveLastPowerSummary(context: Context, summary: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_POWER_SUMMARY, summary)
            .apply()
    }

    fun loadGameProfiles(context: Context): Map<String, GameProfile> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_GAME_PROFILES, "").orEmpty()
        return GameProfileCodec.decode(raw)
    }

    fun saveGameProfiles(context: Context, profiles: Map<String, GameProfile>) {
        val encoded = GameProfileCodec.encode(profiles)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_GAME_PROFILES, encoded)
            .apply()
    }

    fun upsertGameProfile(context: Context, profile: GameProfile): Map<String, GameProfile> {
        val updated = LinkedHashMap(loadGameProfiles(context))
        if (profile.packageName.isBlank() || profile.isDefault()) {
            updated.remove(profile.packageName)
        } else {
            updated[profile.packageName] = profile
        }
        saveGameProfiles(context, updated)
        return updated
    }

    fun removeGameProfile(context: Context, packageName: String): Map<String, GameProfile> {
        val updated = LinkedHashMap(loadGameProfiles(context))
        updated.remove(packageName)
        saveGameProfiles(context, updated)
        return updated
    }

    fun registerListener(
        context: Context,
        listener: SharedPreferences.OnSharedPreferenceChangeListener
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(
        context: Context,
        listener: SharedPreferences.OnSharedPreferenceChangeListener
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .unregisterOnSharedPreferenceChangeListener(listener)
    }
}
