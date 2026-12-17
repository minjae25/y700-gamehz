package com.y700.gamehz

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import rikka.shizuku.Shizuku
import java.util.concurrent.Executors

/**
 * Manages Shizuku permission checks and UserService IPC calls on a single background thread.
 */
data class UltraHdSnapshot(
    val frcEnable: String,
    val interpRate: Int,
    val upscaleRatio: Int,
    val focusedPkg: String
)

data class UltraHdUiData(
    val snapshot: UltraHdSnapshot?,
    val allGppGames: List<String>,
    val installedGppGames: List<String>,
    val installedThirdPartyPackages: List<String> = emptyList()
)

object ShizukuBridge {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()
    private val pendingReadyCallbacks = mutableListOf<(IRefreshRateService?) -> Unit>()

    @Volatile
    private var cachedGppOrderedList: List<String> = emptyList()

    @Volatile
    private var cachedGppAppList: Set<String> = emptySet()

    @Volatile
    private var cachedInstalledSupportedGames: List<String>? = null

    @Volatile
    private var cachedInstalledThirdPartyPackages: List<String>? = null

    @Volatile
    private var boundService: IRefreshRateService? = null

    @Volatile
    private var isBinding: Boolean = false

    private var userServiceArgs: Shizuku.UserServiceArgs? = null

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val stub = IRefreshRateService.Stub.asInterface(service)
            mainHandler.post {
                boundService = stub
                isBinding = false
                val callbacks = pendingReadyCallbacks.toList()
                pendingReadyCallbacks.clear()
                callbacks.forEach { it(stub) }
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            mainHandler.post {
                boundService = null
                isBinding = false
                val callbacks = pendingReadyCallbacks.toList()
                pendingReadyCallbacks.clear()
                callbacks.forEach { it(null) }
            }
        }
    }

    fun isBinderAvailable(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    fun hasPermission(): Boolean {
        if (!isBinderAvailable()) return false
        return runCatching {
            !Shizuku.isPreV11() &&
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }

    fun requestPermission(requestCode: Int) {
        if (!isBinderAvailable()) return
        runCatching {
            if (!Shizuku.isPreV11()) {
                Shizuku.requestPermission(requestCode)
            }
        }
    }

    fun setPeakRefreshRate(
        context: Context,
        hz: Float,
        onResult: (ApplyResult) -> Unit
    ) = runServiceCall(context, onResult) { service ->
        service.setPeakRefreshRate(hz)
    }

    fun setRefreshRates(
        context: Context,
        hz: Float,
        writeAllRates: Boolean,
        writePeakRate: Boolean,
        onResult: (ApplyResult) -> Unit
    ) = runServiceCall(context, onResult) { service ->
        service.setRefreshRates(hz, writeAllRates, writePeakRate)
    }

    fun setUltraHdVision(
        context: Context,
        pkgName: String,
        enabled: Boolean,
        upscaleF: Int,
        interpF: Int,
        baseFPS: Int,
        onResult: (ApplyResult) -> Unit
    ) = runServiceCall(context, onResult) { service ->
        service.setUltraHdVision(pkgName, enabled, upscaleF, interpF, baseFPS)
    }

    private fun runServiceCall(
        context: Context,
        onResult: (ApplyResult) -> Unit,
        call: (IRefreshRateService) -> String
    ) {
        if (!isBinderAvailable()) {
            mainHandler.post {
                onResult(ApplyResult(false, "Shizuku 서버 미실행"))
            }
            return
        }
        if (!hasPermission()) {
            mainHandler.post {
                onResult(ApplyResult(false, "Shizuku 권한 필요"))
            }
            return
        }

        val appCtx = context.applicationContext
        ensureBound(appCtx) { service ->
            if (service == null) {
                onResult(ApplyResult(false, "Shizuku UserService 바인딩 실패"))
                return@ensureBound
            }
            executor.execute {
                val result = try {
                    val reply = call(service)
                    if (reply == "OK") {
                        ApplyResult(true)
                    } else {
                        ApplyResult(false, reply)
                    }
                } catch (t: Throwable) {
                    mainHandler.post { boundService = null }
                    ApplyResult(false, "${t.javaClass.simpleName}: ${t.message ?: "IPC error"}")
                }
                mainHandler.post { onResult(result) }
            }
        }
    }

    fun queryUltraHdState(
        context: Context,
        includeInstalledGames: Boolean = false,
        onResult: (UltraHdSnapshot?, Set<String>, List<String>) -> Unit
    ) {
        queryInternal(
            context = context,
            resolveInstalled = includeInstalledGames,
            forceRefreshInstalled = includeInstalledGames
        ) { uiData ->
            onResult(uiData.snapshot, cachedGppAppList, uiData.installedGppGames)
        }
    }

    fun queryUiSnapshot(
        context: Context,
        forceRefreshGames: Boolean = false,
        onResult: (UltraHdUiData) -> Unit
    ) {
        queryInternal(
            context = context,
            resolveInstalled = true,
            forceRefreshInstalled = forceRefreshGames
        ) { uiData ->
            onResult(uiData)
        }
    }

    private fun queryInternal(
        context: Context,
        resolveInstalled: Boolean,
        forceRefreshInstalled: Boolean,
        onResult: (UltraHdUiData) -> Unit
    ) {
        if (!isBinderAvailable() || !hasPermission()) {
            mainHandler.post {
                onResult(
                    UltraHdUiData(
                        snapshot = null,
                        allGppGames = cachedGppOrderedList,
                        installedGppGames = cachedInstalledSupportedGames.orEmpty(),
                        installedThirdPartyPackages = cachedInstalledThirdPartyPackages.orEmpty()
                    )
                )
            }
            return
        }

        val appCtx = context.applicationContext
        ensureBound(appCtx) { service ->
            if (service == null) {
                onResult(
                    UltraHdUiData(
                        snapshot = null,
                        allGppGames = cachedGppOrderedList,
                        installedGppGames = cachedInstalledSupportedGames.orEmpty(),
                        installedThirdPartyPackages = cachedInstalledThirdPartyPackages.orEmpty()
                    )
                )
                return@ensureBound
            }
            executor.execute {
                try {
                    val snapParts = service.getUltraHdSnapshot().split("|", limit = 4)
                    val snapshot = if (snapParts.size >= 4) {
                        UltraHdSnapshot(
                            frcEnable = snapParts[0],
                            interpRate = snapParts[1].toIntOrNull() ?: 0,
                            upscaleRatio = snapParts[2].toIntOrNull() ?: 0,
                            focusedPkg = snapParts[3]
                        )
                    } else null

                    if (cachedGppOrderedList.isEmpty()) {
                        val ordered = UltraHdPolicy.parseGppAppListOrdered(service.getGppAppListRaw())
                        if (ordered.isNotEmpty()) {
                            cachedGppOrderedList = ordered
                            cachedGppAppList = ordered.toSet()
                        }
                    }
                    val gppOrdered = cachedGppOrderedList
                    val gppSet = cachedGppAppList

                    val existingInstalled = cachedInstalledSupportedGames
                    val existingAllThirdParty = cachedInstalledThirdPartyPackages
                    val allThirdParty: List<String>
                    val installed: List<String>
                    if (!resolveInstalled) {
                        allThirdParty = existingAllThirdParty.orEmpty()
                        installed = existingInstalled.orEmpty()
                    } else if (!forceRefreshInstalled && existingInstalled != null && existingAllThirdParty != null) {
                        allThirdParty = existingAllThirdParty
                        installed = existingInstalled
                    } else {
                        val thirdParty = service.getInstalledThirdPartyPackages()
                            .lineSequence()
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .distinct()
                            .sorted()
                            .toList()
                        cachedInstalledThirdPartyPackages = thirdParty
                        allThirdParty = thirdParty
                        installed = thirdParty.filter { it in gppSet }
                        cachedInstalledSupportedGames = installed
                    }

                    val uiData = UltraHdUiData(
                        snapshot = snapshot,
                        allGppGames = gppOrdered,
                        installedGppGames = installed,
                        installedThirdPartyPackages = allThirdParty
                    )
                    mainHandler.post { onResult(uiData) }
                } catch (_: Throwable) {
                    mainHandler.post {
                        boundService = null
                        onResult(
                            UltraHdUiData(
                                snapshot = null,
                                allGppGames = cachedGppOrderedList,
                                installedGppGames = cachedInstalledSupportedGames.orEmpty(),
                                installedThirdPartyPackages = cachedInstalledThirdPartyPackages.orEmpty()
                            )
                        )
                    }
                }
            }
        }
    }

    fun unbind(context: Context) {
        val args = userServiceArgs ?: buildArgs(context.applicationContext)
        mainHandler.post {
            boundService = null
            isBinding = false
            pendingReadyCallbacks.clear()
        }
        runCatching {
            Shizuku.unbindUserService(args, connection, true)
        }
    }

    private fun ensureBound(
        appContext: Context,
        onReady: (IRefreshRateService?) -> Unit
    ) {
        mainHandler.post {
            val current = boundService
            if (current != null && current.asBinder().pingBinder()) {
                onReady(current)
                return@post
            }
            boundService = null
            pendingReadyCallbacks.add(onReady)
            if (isBinding) {
                return@post
            }
            isBinding = true
            val args = buildArgs(appContext)
            userServiceArgs = args
            val started = runCatching {
                Shizuku.bindUserService(args, connection)
            }.isSuccess
            if (!started) {
                isBinding = false
                val callbacks = pendingReadyCallbacks.toList()
                pendingReadyCallbacks.clear()
                callbacks.forEach { it(null) }
            }
        }
    }

    private fun buildArgs(appContext: Context): Shizuku.UserServiceArgs =
        Shizuku.UserServiceArgs(
            ComponentName(appContext.packageName, RefreshRateUserService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("shizuku_hz")
            .debuggable(false)
            .version(7)
}
