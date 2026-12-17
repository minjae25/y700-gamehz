package com.y700.gamehz

import android.os.Bundle
import android.os.IBinder
import android.os.Parcel
import java.io.File
import java.util.Locale
import kotlin.system.exitProcess

/**
 * Privileged Shizuku UserService running under UID 2000 (shell) to mutate ZUX OS refresh-rate keys
 * and invoke lenovosr (Ultra HD Vision / GPP).
 */
class RefreshRateUserService : IRefreshRateService.Stub() {

    @Volatile
    private var cachedGppAppList: String? = null

    override fun destroy() {
        exitProcess(0)
    }

    override fun setPeakRefreshRate(hz: Float): String =
        setRefreshRates(hz, writeAllRates = true, writePeakRate = true)

    override fun setRefreshRates(hz: Float, writeAllRates: Boolean, writePeakRate: Boolean): String {
        val formatted = String.format(Locale.US, "%.1f", hz)
        val writes = UserServiceCommandPolicy.buildRefreshRateWrites(
            hzFormatted = formatted,
            writeAllRates = writeAllRates,
            writePeakRate = writePeakRate
        )
        return putSettingsBatch(writes) ?: "OK"
    }

    override fun setUltraHdVision(
        pkgName: String?,
        enabled: Boolean,
        upscaleF: Int,
        interpF: Int,
        baseFPS: Int
    ): String = try {
        val smClass = Class.forName("android.os.ServiceManager")
        val getService = smClass.getMethod("getService", String::class.java)
        val binder = getService.invoke(null, "lenovosr") as? IBinder
            ?: return "lenovosr binder unavailable"

        val bundle = Bundle().apply {
            putString("pkgNm", pkgName.orEmpty())
            putBoolean("switchOnOff", enabled)
            putInt("upscaleF", upscaleF)
            putInt("interpF", interpF)
            if (baseFPS > 0) {
                putInt("baseFPS", baseFPS)
            }
        }

        val ret = try {
            val stubClass = Class.forName("zui.lsr.ILsrService\$Stub")
            val asInterface = stubClass.getMethod("asInterface", IBinder::class.java)
            val service = asInterface.invoke(null, binder)
            val switchMethod = service.javaClass.getMethod("switchOnOffGameSR", Bundle::class.java)
            switchMethod.invoke(service, bundle) as Int
        } catch (_: ClassNotFoundException) {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            try {
                data.writeInterfaceToken("zui.lsr.ILsrService")
                data.writeInt(1)
                bundle.writeToParcel(data, 0)
                binder.transact(5, data, reply, 0)
                reply.readException()
                reply.readInt()
            } finally {
                data.recycle()
                reply.recycle()
            }
        }

        if (ret == 1) {
            val writes = UserServiceCommandPolicy.buildUltraHdSwitchWrites(
                enabled = enabled,
                interpF = interpF,
                upscaleF = upscaleF
            )
            putSettingsBatch(writes) ?: "OK"
        } else {
            "switchOnOffGameSR returned $ret"
        }
    } catch (t: Throwable) {
        "${t.javaClass.simpleName}: ${t.message ?: "lenovosr error"}"
    }

    override fun getUltraHdSnapshot(): String {
        val frc = readSystemProp("vendor.gpp.frc.enable", "0x21")
        val interp = readSystemProp("vendor.gpp.gfrc.interp.rate", "0")
        val upscale = readSystemProp("vendor.gpp.gfrc.upscale.ratio", "0")
        val focused = readFocusedPackage().orEmpty()
        return "$frc|$interp|$upscale|$focused"
    }

    override fun getGppAppListRaw(): String {
        cachedGppAppList?.let { return it }
        val text = runCatching { File("/system/etc/gpp_app_list").readText() }.getOrDefault("")
        if (text.isNotBlank()) {
            cachedGppAppList = text
        }
        return text
    }

    override fun getInstalledThirdPartyPackages(): String = try {
        val process = ProcessBuilder("pm", "list", "packages", "-3")
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().use { it.readText() }
        process.waitFor()
        output.lineSequence()
            .map { it.trim().removePrefix("package:") }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    } catch (_: Throwable) {
        ""
    }

    private fun readSystemProp(key: String, defaultValue: String): String = try {
        val spClass = Class.forName("android.os.SystemProperties")
        val getMethod = spClass.getMethod("get", String::class.java, String::class.java)
        (getMethod.invoke(null, key, defaultValue) as? String) ?: defaultValue
    } catch (_: Throwable) {
        defaultValue
    }

    private fun readFocusedPackage(): String? =
        readFocusedPackageFrom(UserServiceCommandPolicy.PRIMARY_FOCUS_DUMPSYS_CMD)
            ?: readFocusedPackageFrom(UserServiceCommandPolicy.FALLBACK_FOCUS_DUMPSYS_CMD)

    private fun readFocusedPackageFrom(command: List<String>): String? = try {
        val process = ProcessBuilder(command)
            .redirectErrorStream(true)
            .start()
        var foundPkg: String? = null
        // Drain stdout completely to avoid EPIPE in system_server WindowManagerService.
        process.inputStream.bufferedReader().use { reader ->
            while (true) {
                val line = reader.readLine() ?: break
                if (foundPkg == null && line.contains("mCurrentFocus=")) {
                    foundPkg = UltraHdPolicy.parseFocusedPackage(line)
                }
            }
        }
        process.waitFor()
        foundPkg
    } catch (_: Throwable) {
        null
    }

    private fun putSettingsBatch(writes: List<SettingWrite>): String? {
        if (writes.isEmpty()) return null
        return try {
            val command = UserServiceCommandPolicy.buildSettingsCommand(writes)
            val process = ProcessBuilder(command)
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
            val exitCode = process.waitFor()
            if (exitCode == 0) null else "settings batch exit=$exitCode: $output"
        } catch (t: Throwable) {
            "settings batch ${t.javaClass.simpleName}: ${t.message ?: "unknown"}"
        }
    }
}
