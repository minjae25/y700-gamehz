package com.y700.gamehz

import android.Manifest
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.y700.gamehz.ui.GameHzActions
import com.y700.gamehz.ui.GameHzApp
import com.y700.gamehz.ui.GameHzUiState
import com.y700.gamehz.ui.theme.GameHzTheme
import rikka.shizuku.Shizuku

class MainActivity : ComponentActivity() {

    private var uiState by mutableStateOf(GameHzUiState())
    private var observersRegistered = false

    private val handler = Handler(Looper.getMainLooper())
    private val debouncedRefreshRunnable = Runnable { refreshUiState(forceRefreshGames = false) }

    private val uiObserver = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            handler.removeCallbacks(debouncedRefreshRunnable)
            handler.postDelayed(debouncedRefreshRunnable, UI_REFRESH_DEBOUNCE_MS)
        }
    }

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        handler.post { refreshLocalStateOnly() }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        handler.post {
            refreshUiState(forceRefreshGames = false)
            ensureServiceSynced()
        }
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        handler.post { refreshUiState(forceRefreshGames = false) }
    }

    private val shizukuPermissionListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == REQ_CODE_SHIZUKU) {
                handler.post {
                    refreshUiState(forceRefreshGames = true)
                    if (grantResult == PackageManager.PERMISSION_GRANTED && uiState.config.enabled) {
                        ensureNotificationAndStart()
                    }
                }
            }
        }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        startMonitorIfPermitted()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(shizukuPermissionListener)

        refreshUiState(forceRefreshGames = false)
        val actions = GameHzActions(
            onRequestShizukuPermission = { ShizukuBridge.requestPermission(REQ_CODE_SHIZUKU) },
            onToggleEnabled = { enabled -> onMasterToggle(enabled) },
            onUpdateConfig = { updated -> onConfigUpdated(updated) },
            onSaveGameProfile = { profile -> onSaveGameProfile(profile) },
            onDeleteGameProfile = { pkg -> onDeleteGameProfile(pkg) },
            onApplyHz = { hz -> applyManualHz(hz) },
            onApplyNow = { applyPolicyNow() },
            onRefreshGames = { refreshUiState(forceRefreshGames = true) }
        )

        setContent {
            GameHzTheme(themeMode = uiState.config.themeMode) {
                GameHzApp(state = uiState, actions = actions)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshUiState(forceRefreshGames = false)
        ensureServiceSynced()
        registerListeners()
    }

    override fun onPause() {
        unregisterListeners()
        handler.removeCallbacks(debouncedRefreshRunnable)
        super.onPause()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        unregisterListeners()
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener)
        super.onDestroy()
    }

    private fun registerListeners() {
        if (observersRegistered) return
        listOf(
            Settings.System.getUriFor(RefreshRateController.KEY_IS_GAME_MODE),
            Settings.Global.getUriFor(RefreshRateController.KEY_GAME_HELPER_MODE),
            Settings.System.getUriFor(RefreshRateController.KEY_PEAK_REFRESH_RATE),
            Settings.System.getUriFor(RefreshRateController.KEY_ALL_RATES)
        ).forEach { uri ->
            contentResolver.registerContentObserver(uri, false, uiObserver)
        }
        PrefsStore.registerListener(this, prefsListener)
        observersRegistered = true
    }

    private fun unregisterListeners() {
        if (!observersRegistered) return
        contentResolver.unregisterContentObserver(uiObserver)
        PrefsStore.unregisterListener(this, prefsListener)
        observersRegistered = false
    }

    private fun refreshLocalStateOnly() {
        val config = PrefsStore.loadConfig(this)
        val reading = BatteryPowerReader.readCurrent(this)
        val powerSummary = if (config.powerStatusBarEnabled) {
            val saved = PrefsStore.loadLastPowerSummary(this)
            if (saved == "꺼짐") PowerPolicy.formatInlineSummary(reading) else saved
        } else {
            PowerPolicy.formatInlineSummary(reading)
        }
        uiState = uiState.copy(
            config = config,
            device = RefreshRateController.readDeviceState(this),
            shizukuAlive = ShizukuBridge.isBinderAvailable(),
            shizukuGranted = ShizukuBridge.hasPermission(),
            lastStatus = PrefsStore.loadLastStatus(this),
            lastUltraHdStatus = PrefsStore.loadLastUltraHdStatus(this),
            powerReading = reading,
            powerSummary = powerSummary,
            gameProfiles = PrefsStore.loadGameProfiles(this)
        )
    }

    private fun refreshUiState(forceRefreshGames: Boolean) {
        refreshLocalStateOnly()
        if (uiState.shizukuAlive && uiState.shizukuGranted) {
            ShizukuBridge.queryUiSnapshot(this, forceRefreshGames = forceRefreshGames) { uiData ->
                val frcLabel = when (uiData.snapshot?.frcEnable) {
                    "0x22" -> "켜짐 (0x22 / 보간=${uiData.snapshot.interpRate}, 초해상=${uiData.snapshot.upscaleRatio})"
                    "0x21" -> "꺼짐 (0x21)"
                    null -> "조회 실패"
                    else -> uiData.snapshot.frcEnable
                }
                uiState = uiState.copy(
                    ultraHdFrcState = frcLabel,
                    allGppGames = uiData.allGppGames,
                    installedGppGames = uiData.installedGppGames,
                    installedPackages = uiData.installedThirdPartyPackages
                )
            }
        }
    }

    private fun ensureServiceSynced() {
        val needsAutoHz = uiState.config.enabled && uiState.shizukuAlive && uiState.shizukuGranted
        val needsPower = uiState.config.powerStatusBarEnabled
        if ((needsAutoHz || needsPower) && !GameModeMonitorService.isRunning) {
            GameModeMonitorService.start(this)
        }
    }

    private fun onMasterToggle(enabled: Boolean) {
        val updated = uiState.config.copy(enabled = enabled)
        uiState = uiState.copy(config = updated)
        PrefsStore.saveConfig(this, updated)
        if (enabled) {
            ensureNotificationAndStart()
        } else {
            GameModeMonitorService.stopAndRestore(this)
            handler.postDelayed({ refreshUiState(forceRefreshGames = false) }, POST_APPLY_REFRESH_MS)
        }
        GameHzTileService.requestRefresh(this)
    }

    private fun ensureNotificationAndStart() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        startMonitorIfPermitted()
    }

    private fun startMonitorIfPermitted() {
        val cfg = uiState.config
        val canRunAutoHz = cfg.enabled && ShizukuBridge.hasPermission()
        if (canRunAutoHz || cfg.powerStatusBarEnabled) {
            GameModeMonitorService.start(this)
            handler.postDelayed({ refreshUiState(forceRefreshGames = false) }, POST_APPLY_REFRESH_MS)
        }
    }

    private fun onConfigUpdated(updated: PolicyConfig) {
        val previous = uiState.config
        uiState = uiState.copy(config = updated)
        PrefsStore.saveConfig(this, updated)

        if (!updated.requiresMonitorServiceRefresh(previous)) {
            return
        }

        val turnedOnPower = !previous.powerStatusBarEnabled && updated.powerStatusBarEnabled
        if (turnedOnPower) {
            ensureNotificationAndStart()
        } else if (updated.powerStatusBarEnabled || (updated.enabled && ShizukuBridge.hasPermission())) {
            GameModeMonitorService.refresh(this)
            handler.postDelayed({ refreshUiState(forceRefreshGames = false) }, POST_APPLY_REFRESH_MS)
        } else if (GameModeMonitorService.isRunning) {
            GameModeMonitorService.refresh(this)
        }
        GameHzTileService.requestRefresh(this)
    }

    private fun onSaveGameProfile(profile: GameProfile) {
        val updatedProfiles = PrefsStore.upsertGameProfile(this, profile)
        uiState = uiState.copy(gameProfiles = updatedProfiles)
        if (uiState.config.enabled && ShizukuBridge.hasPermission()) {
            GameModeMonitorService.refresh(this)
            handler.postDelayed({ refreshUiState(forceRefreshGames = false) }, POST_APPLY_REFRESH_MS)
        }
    }

    private fun onDeleteGameProfile(packageName: String) {
        val updatedProfiles = PrefsStore.removeGameProfile(this, packageName)
        uiState = uiState.copy(gameProfiles = updatedProfiles)
        if (uiState.config.enabled && ShizukuBridge.hasPermission()) {
            GameModeMonitorService.refresh(this)
            handler.postDelayed({ refreshUiState(forceRefreshGames = false) }, POST_APPLY_REFRESH_MS)
        }
    }

    private fun applyManualHz(hz: Float) {
        if (!ShizukuBridge.hasPermission()) {
            ShizukuBridge.requestPermission(REQ_CODE_SHIZUKU)
            return
        }
        ShizukuBridge.setPeakRefreshRate(this, hz) { res ->
            val msg = if (res.success) {
                "수동 ${hz.toInt()}Hz 적용"
            } else {
                "수동 변경 실패 (${res.errorMessage ?: "원인 불명"})"
            }
            PrefsStore.saveLastStatus(this, msg)
            refreshUiState(forceRefreshGames = false)
        }
    }

    private fun applyPolicyNow() {
        if (!ShizukuBridge.hasPermission()) {
            ShizukuBridge.requestPermission(REQ_CODE_SHIZUKU)
            return
        }
        if (uiState.config.enabled) {
            GameModeMonitorService.refresh(this)
            handler.postDelayed({ refreshUiState(forceRefreshGames = false) }, POST_APPLY_REFRESH_MS)
            return
        }

        val tempConfig = uiState.config.copy(enabled = true)
        val decision = RefreshRatePolicy.resolveTarget(tempConfig, uiState.device)
        val target = decision.targetHz
        if (target == null) {
            PrefsStore.saveLastStatus(this, "1회 적용: ${decision.reason}")
            refreshUiState(forceRefreshGames = false)
            return
        }
        ShizukuBridge.setPeakRefreshRate(this, target) { res ->
            val msg = if (res.success) {
                "1회 적용: ${decision.reason}"
            } else {
                "1회 적용 실패 (${res.errorMessage ?: "원인 불명"})"
            }
            PrefsStore.saveLastStatus(this, msg)
            refreshUiState(forceRefreshGames = false)
        }
    }

    companion object {
        private const val REQ_CODE_SHIZUKU = 2001
        private const val UI_REFRESH_DEBOUNCE_MS = 180L
        private const val POST_APPLY_REFRESH_MS = 450L
    }
}
