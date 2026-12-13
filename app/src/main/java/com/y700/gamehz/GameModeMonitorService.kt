package com.y700.gamehz

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import androidx.core.app.NotificationCompat

/**
 * Lightweight ForegroundService observing ZUX OS game-mode settings via ContentObserver.
 */
class GameModeMonitorService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val recentWritesMs = ArrayDeque<Long>()
    private var cooldownUntilMs = 0L
    private var observersRegistered = false
    private var isStopping = false
    private var stopFinished = false
    private var ultraHdActiveByUs = false
    private var ultraHdFocusRetryPending = false
    private var lastTargetHz: Float? = null
    private var lastNotifiedStatus: String? = null
    private val peakRefreshRateUri: Uri =
        Settings.System.getUriFor(RefreshRateController.KEY_PEAK_REFRESH_RATE)
    private var pendingNonPeakTrigger = true

    private val evaluateRunnable = Runnable { evaluateAndApply() }
    private val ultraHdRetryRunnable = Runnable {
        ultraHdFocusRetryPending = false
        if (!isStopping) {
            val cfg = PrefsStore.loadConfig(this)
            val st = RefreshRateController.readDeviceState(this)
            evaluateUltraHd(cfg, st, allowRetry = false)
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
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                handleStopAndRestore()
                return START_NOT_STICKY
            }
            ACTION_REFRESH_CONFIG, ACTION_START, null -> {
                isStopping = false
                stopFinished = false
                pendingNonPeakTrigger = true
                lastNotifiedStatus = null
                startForeground(NOTIFICATION_ID, buildNotification(PrefsStore.loadLastStatus(this)))
                registerObserversIfNeeded()
                evaluateAndApply()
                return START_STICKY
            }
            else -> return START_STICKY
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(evaluateRunnable)
        mainHandler.removeCallbacks(ultraHdRetryRunnable)
        lastNotifiedStatus = null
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
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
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
        if (!triggeredByPeakOnly) {
            evaluateUltraHd(config, state, allowRetry = true)
        }
        if (triggeredByPeakOnly && RefreshRatePolicy.shouldIgnorePeakOnlyTrigger(state)) {
            return
        }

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

    private fun handleStopAndRestore() {
        isStopping = true
        lastTargetHz = null
        lastNotifiedStatus = null
        cooldownUntilMs = 0L
        recentWritesMs.clear()
        mainHandler.removeCallbacks(evaluateRunnable)
        unregisterObservers()
        val config = PrefsStore.loadConfig(this)

        val finishStop = Runnable {
            if (stopFinished) return@Runnable
            stopFinished = true
            ShizukuBridge.unbind(this)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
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

    private fun evaluateUltraHd(
        config: PolicyConfig,
        state: DeviceGameState,
        allowRetry: Boolean
    ) {
        if (isStopping) return
        if (!config.ultraHdEnabled) {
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
            val decision = UltraHdPolicy.resolve(config, state, snapshot?.focusedPkg, gppList)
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
                    val focused = snapshot?.focusedPkg.orEmpty()
                    if (allowRetry && state.isGameMode &&
                        (focused.isEmpty() || focused == "com.zui.launcher" || focused == "com.zui.game.service")
                    ) {
                        if (!ultraHdFocusRetryPending) {
                            ultraHdFocusRetryPending = true
                            mainHandler.postDelayed(ultraHdRetryRunnable, ULTRA_HD_FOCUS_RETRY_MS)
                        }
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

    private fun updateStatus(text: String) {
        if (text == lastNotifiedStatus) return
        lastNotifiedStatus = text
        PrefsStore.saveLastStatus(this, text)
        val manager = getSystemService(NotificationManager::class.java)
        manager?.notify(NOTIFICATION_ID, buildNotification(text))
        GameHzTileService.requestRefresh(this)
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "GameHz 자동 주사율 감시",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "게임 어시스턴트 상태에 따라 주사율을 자동 전환합니다."
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(statusText: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingOpen = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile_hz)
            .setContentTitle("GameHz 자동 주사율")
            .setContentText(statusText)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(pendingOpen)
            .build()
    }

    companion object {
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
