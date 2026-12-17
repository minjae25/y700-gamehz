package com.y700.gamehz

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Lightweight ForegroundService observing ZUX OS game-mode settings via ContentObserver.
 */
class GameModeMonitorService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val recentWritesMs = ArrayDeque<Long>()
    private var cooldownUntilMs = 0L
    private var observersRegistered = false
    private var powerReceiverRegistered = false
    private var isStopping = false
    private var stopFinished = false
    private var ultraHdActiveByUs = false
    private var ultraHdFocusRetryPending = false
    private var lastTargetHz: Float? = null
    private var lastNotifiedStatus: String? = null
    private var lastNotifiedIconKey: String? = null
    private var lastNotifiedTitle: String? = null
    private var lastSavedPowerSummary: String? = null
    private var currentPowerReading: PowerReading? = null
    private var lastBatteryIntent: Intent? = null
    private var isScreenInteractive = true
    private val peakRefreshRateUri: Uri =
        Settings.System.getUriFor(RefreshRateController.KEY_PEAK_REFRESH_RATE)
    private var pendingNonPeakTrigger = true

    private val evaluateRunnable = Runnable { evaluateAndApply() }
    private val powerTickRunnable = Runnable { samplePowerAndScheduleNext() }
    private val ultraHdRetryRunnable = Runnable {
        ultraHdFocusRetryPending = false
        if (!isStopping) {
            val cfg = PrefsStore.loadConfig(this)
            val profiles = PrefsStore.loadGameProfiles(this)
            val st = RefreshRateController.readDeviceState(this)
            evaluateWithFocusedPackage(
                baseConfig = cfg,
                profiles = profiles,
                state = st,
                applyHzFromEffective = st.isGameMode && profiles.isNotEmpty(),
                allowRetry = false
            )
        }
    }

    private val powerBroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    lastBatteryIntent = intent
                }
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenInteractive = false
                    mainHandler.removeCallbacks(powerTickRunnable)
                }
                Intent.ACTION_SCREEN_ON -> {
                    isScreenInteractive = true
                    val cfg = PrefsStore.loadConfig(this@GameModeMonitorService)
                    if (cfg.powerStatusBarEnabled && !isStopping) {
                        mainHandler.removeCallbacks(powerTickRunnable)
                        mainHandler.post(powerTickRunnable)
                    }
                }
            }
        }
    }

    private val settingsObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            if (uri == null || uri != peakRefreshRateUri) {
                pendingNonPeakTrigger = true
            }
            scheduleEvaluation()
        }
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        isScreenInteractive = getSystemService(PowerManager::class.java)?.isInteractive ?: true
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val config = PrefsStore.loadConfig(this)
        when (intent?.action) {
            ACTION_STOP -> {
                handleStopAndRestore(keepPowerMonitor = config.powerStatusBarEnabled)
                return if (config.powerStatusBarEnabled) START_STICKY else START_NOT_STICKY
            }
            ACTION_REFRESH_CONFIG, ACTION_START, null -> {
                if (!config.enabled && !config.powerStatusBarEnabled) {
                    stopPowerMonitoring()
                    unregisterObservers()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return START_NOT_STICKY
                }
                isStopping = false
                stopFinished = false
                if (config.powerStatusBarEnabled) {
                    currentPowerReading = BatteryPowerReader.readCurrent(this, lastBatteryIntent)
                } else {
                    currentPowerReading = null
                }
                val initialStatus = PrefsStore.loadLastStatus(this)
                startForeground(
                    NOTIFICATION_ID,
                    buildNotification(initialStatus, currentPowerReading, config.enabled)
                )
                lastNotifiedTitle = notificationTitle(config.enabled, currentPowerReading != null)
                lastNotifiedIconKey = currentPowerReading?.let(PowerPolicy::formatIconKey)
                lastNotifiedStatus = composeNotificationText(initialStatus, currentPowerReading, config.enabled)

                if (config.enabled) {
                    pendingNonPeakTrigger = true
                    registerObserversIfNeeded()
                    evaluateAndApply()
                } else {
                    unregisterObservers()
                    mainHandler.removeCallbacks(evaluateRunnable)
                    mainHandler.removeCallbacks(ultraHdRetryRunnable)
                    lastTargetHz = null
                }

                syncPowerMonitoring(config)
                return START_STICKY
            }
            else -> return START_STICKY
        }
    }

    override fun onDestroy() {
        isRunning = false
        mainHandler.removeCallbacks(evaluateRunnable)
        mainHandler.removeCallbacks(ultraHdRetryRunnable)
        mainHandler.removeCallbacks(powerTickRunnable)
        lastNotifiedStatus = null
        lastNotifiedIconKey = null
        lastNotifiedTitle = null
        stopPowerMonitoring()
        unregisterObservers()
        ShizukuBridge.unbind(this)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun registerObserversIfNeeded() {
        if (observersRegistered) return
        val resolver = contentResolver
        listOf(
            Settings.System.getUriFor(RefreshRateController.KEY_IS_GAME_MODE),
            Settings.Global.getUriFor(RefreshRateController.KEY_GAME_HELPER_MODE),
            Settings.System.getUriFor(RefreshRateController.KEY_PEAK_REFRESH_RATE),
            Settings.System.getUriFor(RefreshRateController.KEY_ALL_RATES)
        ).forEach { uri ->
            resolver.registerContentObserver(uri, false, settingsObserver)
        }
        observersRegistered = true
    }

    private fun unregisterObservers() {
        if (!observersRegistered) return
        contentResolver.unregisterContentObserver(settingsObserver)
        observersRegistered = false
    }

    private fun scheduleEvaluation() {
        if (isStopping) return
        mainHandler.removeCallbacks(evaluateRunnable)
        mainHandler.postDelayed(evaluateRunnable, DEBOUNCE_MS)
    }

    private fun evaluateAndApply() {
        if (isStopping) return
        val triggeredByPeakOnly = !pendingNonPeakTrigger
        pendingNonPeakTrigger = false

        val config = PrefsStore.loadConfig(this)
        if (!config.enabled) {
            updateStatus("자동 제어 꺼짐")
            unregisterObservers()
            if (!config.powerStatusBarEnabled) {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            return
        }

        if (!ShizukuBridge.isBinderAvailable()) {
            updateStatus("Shizuku 서버 미실행")
            return
        }
        if (!ShizukuBridge.hasPermission()) {
            updateStatus("Shizuku 권한 필요")
            return
        }

        val state = RefreshRateController.readDeviceState(this)
        val profiles = PrefsStore.loadGameProfiles(this)
        val usePerGameProfile = state.isGameMode && profiles.isNotEmpty()
        val shouldApplyHz = !(triggeredByPeakOnly && RefreshRatePolicy.shouldIgnorePeakOnlyTrigger(state))

        if (usePerGameProfile && !triggeredByPeakOnly) {
            evaluateWithFocusedPackage(
                baseConfig = config,
                profiles = profiles,
                state = state,
                applyHzFromEffective = shouldApplyHz,
                allowRetry = true
            )
            return
        }

        if (!triggeredByPeakOnly) {
            evaluateWithFocusedPackage(
                baseConfig = config,
                profiles = profiles,
                state = state,
                applyHzFromEffective = false,
                allowRetry = true
            )
        }
        if (!shouldApplyHz) {
            return
        }

        applyRefreshRateDecision(config, state)
    }

    private fun applyRefreshRateDecision(config: PolicyConfig, state: DeviceGameState) {
        val decision = RefreshRatePolicy.resolveTarget(config, state)
        val targetHz = decision.targetHz
        if (targetHz == null) {
            lastTargetHz = null
            updateStatus(decision.reason)
            return
        }

        if (lastTargetHz != targetHz) {
            lastTargetHz = targetHz
            cooldownUntilMs = 0L
            recentWritesMs.clear()
        }

        val writePlan = RefreshRatePolicy.planWrite(
            currentPeakHz = state.currentPeakHz,
            targetHz = targetHz,
            currentAllRatesHz = state.currentAllRatesHz
        )
        if (!writePlan.anyWrite) {
            updateStatus(decision.reason)
            return
        }

        val now = SystemClock.elapsedRealtime()
        if (now < cooldownUntilMs) {
            updateStatus("시스템 덮어쓰기 감지 — 일시 대기")
            return
        }

        while (recentWritesMs.isNotEmpty() && now - recentWritesMs.first() > LOOP_WINDOW_MS) {
            recentWritesMs.removeFirst()
        }
        if (recentWritesMs.size >= MAX_WRITES_IN_WINDOW) {
            cooldownUntilMs = now + COOLDOWN_MS
            updateStatus("연속 변경 보호 쿨다운 (10초)")
            return
        }

        ShizukuBridge.setRefreshRates(
            this,
            targetHz,
            writePlan.writeAllRates,
            writePlan.writePeakRate
        ) { applyResult ->
            if (isStopping) return@setRefreshRates
            if (applyResult.success) {
                recentWritesMs.addLast(SystemClock.elapsedRealtime())
                updateStatus(decision.reason)
            } else {
                updateStatus("주사율 변경 실패 (${applyResult.errorMessage ?: "원인 불명"})")
            }
        }
    }

    private fun handleStopAndRestore(keepPowerMonitor: Boolean) {
        isStopping = !keepPowerMonitor
        lastTargetHz = null
        cooldownUntilMs = 0L
        recentWritesMs.clear()
        mainHandler.removeCallbacks(evaluateRunnable)
        mainHandler.removeCallbacks(ultraHdRetryRunnable)
        unregisterObservers()
        val config = PrefsStore.loadConfig(this)

        val finishStop = Runnable {
            if (stopFinished) return@Runnable
            stopFinished = true
            ShizukuBridge.unbind(this)
            if (keepPowerMonitor) {
                syncPowerMonitoring(PrefsStore.loadConfig(this))
            } else {
                stopPowerMonitoring()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }

        if (ShizukuBridge.hasPermission()) {
            mainHandler.postDelayed(finishStop, STOP_TIMEOUT_MS)
            ShizukuBridge.setPeakRefreshRate(this, config.restoreHz) { applyResult ->
                val hzMsg = if (applyResult.success) {
                    "중지됨 (${config.restoreHz.toInt()}Hz 원복)"
                } else {
                    "중지됨 (원복 실패: ${applyResult.errorMessage ?: "원인 불명"})"
                }
                if (ultraHdActiveByUs || config.ultraHdEnabled) {
                    ShizukuBridge.setUltraHdVision(this, "", false, 0, 0, 0) {
                        ultraHdActiveByUs = false
                        PrefsStore.saveLastUltraHdStatus(this, "중지됨 (OFF 원복)")
                        mainHandler.removeCallbacks(finishStop)
                        updateStatus(hzMsg)
                        finishStop.run()
                    }
                } else {
                    mainHandler.removeCallbacks(finishStop)
                    updateStatus(hzMsg)
                    finishStop.run()
                }
            }
        } else {
            updateStatus("중지됨")
            finishStop.run()
        }
    }

    private fun evaluateWithFocusedPackage(
        baseConfig: PolicyConfig,
        profiles: Map<String, GameProfile>,
        state: DeviceGameState,
        applyHzFromEffective: Boolean,
        allowRetry: Boolean
    ) {
        if (isStopping) return
        val anyForceOnProfile = profiles.values.any { it.ultraHdMode == GameUltraHdMode.FORCE_ON }
        if (!applyHzFromEffective && !baseConfig.ultraHdEnabled && !anyForceOnProfile) {
            if (ultraHdActiveByUs) {
                ultraHdActiveByUs = false
                ShizukuBridge.setUltraHdVision(this, "", false, 0, 0, 0) { res ->
                    val status = if (res.success) "꺼짐 (OFF 원복)" else "원복 실패 (${res.errorMessage ?: "오류"})"
                    PrefsStore.saveLastUltraHdStatus(this, status)
                }
            } else {
                PrefsStore.saveLastUltraHdStatus(this, "자동 적용 꺼짐")
            }
            return
        }

        ShizukuBridge.queryUltraHdState(this) { snapshot, gppList, _ ->
            if (isStopping) return@queryUltraHdState
            val focusedPkg = snapshot?.focusedPkg
            val effectiveConfig = if (state.isGameMode) {
                GameProfilePolicy.effectiveConfig(baseConfig, focusedPkg, profiles)
            } else {
                baseConfig
            }

            if (applyHzFromEffective) {
                applyRefreshRateDecision(effectiveConfig, state)
            }

            if (!effectiveConfig.ultraHdEnabled) {
                if (ultraHdActiveByUs || snapshot?.frcEnable == "0x22") {
                    ultraHdActiveByUs = false
                    ShizukuBridge.setUltraHdVision(this, "", false, 0, 0, 0) { res ->
                        val status = if (res.success) {
                            if (state.isGameMode) "개별 프로파일 (Ultra HD OFF)" else "평상시 (Ultra HD OFF)"
                        } else {
                            "원복 실패 (${res.errorMessage ?: "오류"})"
                        }
                        PrefsStore.saveLastUltraHdStatus(this, status)
                    }
                } else {
                    PrefsStore.saveLastUltraHdStatus(
                        this,
                        if (state.isGameMode && profiles.containsKey(focusedPkg)) {
                            "개별 프로파일 (Ultra HD OFF)"
                        } else {
                            "자동 적용 꺼짐"
                        }
                    )
                }
                if (allowRetry && state.isGameMode &&
                    (focusedPkg.isNullOrEmpty() || focusedPkg == "com.zui.launcher" || focusedPkg == "com.zui.game.service")
                ) {
                    scheduleFocusRetry()
                }
                return@queryUltraHdState
            }

            val decision = UltraHdPolicy.resolve(effectiveConfig, state, focusedPkg, gppList)
            when (decision.action) {
                UltraHdAction.NO_OP -> {
                    PrefsStore.saveLastUltraHdStatus(this, decision.reason)
                }
                UltraHdAction.TURN_ON -> {
                    mainHandler.removeCallbacks(ultraHdRetryRunnable)
                    ultraHdFocusRetryPending = false
                    val alreadyMatched = snapshot != null &&
                        snapshot.frcEnable == "0x22" &&
                        snapshot.interpRate == decision.interpF &&
                        snapshot.upscaleRatio == decision.upscaleF
                    if (alreadyMatched) {
                        ultraHdActiveByUs = true
                        PrefsStore.saveLastUltraHdStatus(this, decision.reason)
                    } else {
                        ShizukuBridge.setUltraHdVision(
                            this,
                            decision.pkgName,
                            true,
                            decision.upscaleF,
                            decision.interpF,
                            decision.baseFPS
                        ) { res ->
                            if (res.success) {
                                ultraHdActiveByUs = true
                                PrefsStore.saveLastUltraHdStatus(this, decision.reason)
                            } else {
                                PrefsStore.saveLastUltraHdStatus(
                                    this,
                                    "Ultra HD 적용 실패 (${res.errorMessage ?: "오류"})"
                                )
                            }
                        }
                    }
                }
                UltraHdAction.TURN_OFF -> {
                    val focused = focusedPkg.orEmpty()
                    if (allowRetry && state.isGameMode &&
                        (focused.isEmpty() || focused == "com.zui.launcher" || focused == "com.zui.game.service")
                    ) {
                        scheduleFocusRetry()
                    }
                    if (ultraHdActiveByUs || snapshot?.frcEnable == "0x22") {
                        ultraHdActiveByUs = false
                        ShizukuBridge.setUltraHdVision(this, "", false, 0, 0, 0) { res ->
                            val msg = if (res.success) decision.reason else "원복 실패 (${res.errorMessage ?: "오류"})"
                            PrefsStore.saveLastUltraHdStatus(this, msg)
                        }
                    } else {
                        PrefsStore.saveLastUltraHdStatus(this, decision.reason)
                    }
                }
            }
        }
    }

    private fun scheduleFocusRetry() {
        if (!ultraHdFocusRetryPending) {
            ultraHdFocusRetryPending = true
            mainHandler.postDelayed(ultraHdRetryRunnable, ULTRA_HD_FOCUS_RETRY_MS)
        }
    }

    private fun syncPowerMonitoring(config: PolicyConfig) {
        if (!config.powerStatusBarEnabled) {
            stopPowerMonitoring()
            val status = PrefsStore.loadLastStatus(this)
            postNotificationIfChanged(status, null, config.enabled)
            return
        }
        registerPowerReceiverIfNeeded()
        mainHandler.removeCallbacks(powerTickRunnable)
        if (isScreenInteractive) {
            mainHandler.post(powerTickRunnable)
        }
    }

    private fun registerPowerReceiverIfNeeded() {
        if (powerReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        lastBatteryIntent = ContextCompat.registerReceiver(
            this,
            powerBroadcastReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        powerReceiverRegistered = true
    }

    private fun stopPowerMonitoring() {
        mainHandler.removeCallbacks(powerTickRunnable)
        if (powerReceiverRegistered) {
            runCatching { unregisterReceiver(powerBroadcastReceiver) }
            powerReceiverRegistered = false
        }
        currentPowerReading = null
        lastSavedPowerSummary = null
        PrefsStore.saveLastPowerSummary(this, "꺼짐")
    }

    private fun samplePowerAndScheduleNext() {
        val config = PrefsStore.loadConfig(this)
        if (isStopping || !config.powerStatusBarEnabled) return

        val reading = BatteryPowerReader.readCurrent(this, lastBatteryIntent)
        currentPowerReading = reading
        val summary = PowerPolicy.formatInlineSummary(reading)
        if (summary != lastSavedPowerSummary) {
            lastSavedPowerSummary = summary
            PrefsStore.saveLastPowerSummary(this, summary)
        }
        postNotificationIfChanged(PrefsStore.loadLastStatus(this), reading, config.enabled)

        if (isScreenInteractive) {
            val delayMs = PowerPolicy.clampIntervalSec(config.powerRefreshIntervalSec) * 1000L
            mainHandler.removeCallbacks(powerTickRunnable)
            mainHandler.postDelayed(powerTickRunnable, delayMs)
        }
    }

    private fun updateStatus(text: String) {
        PrefsStore.saveLastStatus(this, text)
        val config = PrefsStore.loadConfig(this)
        val reading = if (config.powerStatusBarEnabled) currentPowerReading else null
        postNotificationIfChanged(text, reading, config.enabled)
        GameHzTileService.requestRefresh(this)
    }

    private fun postNotificationIfChanged(
        statusText: String,
        powerReading: PowerReading?,
        autoHzEnabled: Boolean
    ) {
        val title = notificationTitle(autoHzEnabled, powerReading != null)
        val body = composeNotificationText(statusText, powerReading, autoHzEnabled)
        val iconKey = powerReading?.let(PowerPolicy::formatIconKey)
        if (title == lastNotifiedTitle && body == lastNotifiedStatus && iconKey == lastNotifiedIconKey) {
            return
        }
        lastNotifiedTitle = title
        lastNotifiedStatus = body
        lastNotifiedIconKey = iconKey
        val manager = getSystemService(NotificationManager::class.java)
        manager?.notify(NOTIFICATION_ID, buildNotification(statusText, powerReading, autoHzEnabled))
    }

    private fun notificationTitle(autoHzEnabled: Boolean, hasPower: Boolean): String = when {
        autoHzEnabled && hasPower -> "GameHz 자동 주사율 · 전력"
        autoHzEnabled -> "GameHz 자동 주사율"
        else -> "GameHz 소비 전력"
    }

    private fun composeNotificationText(
        statusText: String,
        powerReading: PowerReading?,
        autoHzEnabled: Boolean
    ): String {
        val powerText = powerReading?.let(PowerPolicy::formatInlineSummary)
        return when {
            autoHzEnabled && powerText != null -> "$statusText · $powerText"
            powerText != null -> powerText
            else -> statusText
        }
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "GameHz 자동 주사율 · 소비 전력",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "게임 어시스턴트 주사율 자동 전환 및 상단바 소비 전력(W) 표시"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(
        statusText: String,
        powerReading: PowerReading?,
        autoHzEnabled: Boolean
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingOpen = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle(notificationTitle(autoHzEnabled, powerReading != null))
            .setContentText(composeNotificationText(statusText, powerReading, autoHzEnabled))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(pendingOpen)
        if (powerReading != null) {
            builder.setSmallIcon(StatusBarWattIcon.createIcon(powerReading))
            builder.setColor(PowerPolicy.accentColorArgb(PowerPolicy.visualState(powerReading)))
        } else {
            builder.setSmallIcon(R.drawable.ic_tile_hz)
        }
        return builder.build()
    }

    companion object {
        @Volatile
        var isRunning: Boolean = false
            private set

        private const val CHANNEL_ID = "gamehz_monitor"
        private const val NOTIFICATION_ID = 1001
        private const val DEBOUNCE_MS = 350L
        private const val LOOP_WINDOW_MS = 10_000L
        private const val MAX_WRITES_IN_WINDOW = 4
        private const val COOLDOWN_MS = 10_000L
        private const val STOP_TIMEOUT_MS = 2000L
        private const val ULTRA_HD_FOCUS_RETRY_MS = 800L

        const val ACTION_START = "com.y700.gamehz.action.START"
        const val ACTION_STOP = "com.y700.gamehz.action.STOP"
        const val ACTION_REFRESH_CONFIG = "com.y700.gamehz.action.REFRESH_CONFIG"

        fun start(context: Context) {
            val intent = Intent(context, GameModeMonitorService::class.java).apply {
                action = ACTION_START
            }
            context.startForegroundService(intent)
        }

        fun refresh(context: Context) {
            val intent = Intent(context, GameModeMonitorService::class.java).apply {
                action = ACTION_REFRESH_CONFIG
            }
            context.startForegroundService(intent)
        }

        fun stopAndRestore(context: Context) {
            val intent = Intent(context, GameModeMonitorService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
