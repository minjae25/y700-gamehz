package com.y700.gamehz

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Typeface
import android.graphics.drawable.Icon
import android.os.BatteryManager
import com.y700.gamehz.PowerVisualState.BYPASS
import com.y700.gamehz.PowerVisualState.CHARGING
import com.y700.gamehz.PowerVisualState.DISCHARGING
import com.y700.gamehz.PowerVisualState.UNAVAILABLE
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class PowerVisualState { DISCHARGING, CHARGING, BYPASS, UNAVAILABLE }

data class PowerReading(
    val watts: Float,
    val currentMilliAmps: Int,
    val voltageMilliVolts: Int,
    val isCharging: Boolean,
    val isBypassOrIdle: Boolean,
    val available: Boolean
)

object PowerPolicy {
    const val MIN_INTERVAL_SEC = 2
    const val MAX_INTERVAL_SEC = 10
    const val DEFAULT_INTERVAL_SEC = 3
    val INTERVAL_OPTIONS: List<Int> = (MIN_INTERVAL_SEC..MAX_INTERVAL_SEC).toList()

    const val BATTERY_STATUS_CHARGING = 2
    const val BATTERY_STATUS_DISCHARGING = 3
    const val BATTERY_STATUS_NOT_CHARGING = 4
    const val BATTERY_STATUS_FULL = 5
    const val IDLE_CURRENT_THRESHOLD_UA = 5_000

    fun clampIntervalSec(value: Int): Int = value.coerceIn(MIN_INTERVAL_SEC, MAX_INTERVAL_SEC)

    fun computeReading(
        currentMicroAmps: Int,
        voltageMilliVolts: Int,
        batteryStatus: Int,
        plugged: Int
    ): PowerReading {
        if (currentMicroAmps == Int.MIN_VALUE || voltageMilliVolts <= 0) {
            return PowerReading(
                watts = 0f,
                currentMilliAmps = 0,
                voltageMilliVolts = 0,
                isCharging = false,
                isBypassOrIdle = false,
                available = false
            )
        }
        val isCharging = batteryStatus == BATTERY_STATUS_CHARGING
        val absUA = abs(currentMicroAmps.toLong())
        val isBypassOrIdle = plugged != 0 && !isCharging && absUA < IDLE_CURRENT_THRESHOLD_UA
        val watts = (absUA * voltageMilliVolts.toLong()) / 1_000_000_000.0f
        val milliAmps = ((absUA + 500L) / 1000L).toInt()
        return PowerReading(
            watts = watts,
            currentMilliAmps = milliAmps,
            voltageMilliVolts = voltageMilliVolts,
            isCharging = isCharging,
            isBypassOrIdle = isBypassOrIdle,
            available = true
        )
    }

    fun visualState(reading: PowerReading): PowerVisualState = when {
        !reading.available -> UNAVAILABLE
        reading.isBypassOrIdle -> BYPASS
        reading.isCharging -> CHARGING
        else -> DISCHARGING
    }

    fun accentColorArgb(state: PowerVisualState): Int = when (state) {
        DISCHARGING -> 0xFFFF453A.toInt()
        CHARGING -> 0xFF34C759.toInt()
        BYPASS -> 0xFF34C759.toInt()
        UNAVAILABLE -> 0xFF9CA3AF.toInt()
    }

    fun formatStatusBarText(reading: PowerReading): String = when (visualState(reading)) {
        UNAVAILABLE -> "--"
        BYPASS -> "BYPASS"
        CHARGING -> if (reading.watts < 10f) {
            String.format(Locale.US, "+%.1f", reading.watts)
        } else {
            String.format(Locale.US, "+%d", reading.watts.roundToInt())
        }
        DISCHARGING -> if (reading.watts < 10f) {
            String.format(Locale.US, "-%.1f", reading.watts)
        } else {
            String.format(Locale.US, "-%d", reading.watts.roundToInt())
        }
    }

    fun formatIconKey(reading: PowerReading): String =
        "${visualState(reading).name}|${formatStatusBarText(reading)}"

    fun formatInlineSummary(reading: PowerReading): String = when (visualState(reading)) {
        UNAVAILABLE -> "측정 대기 중"
        BYPASS -> String.format(Locale.US, "바이패스 대기 · %.2fV", reading.voltageMilliVolts / 1000f)
        CHARGING -> String.format(
            Locale.US,
            "충전 +%.2f W (%dmA · %.2fV)",
            reading.watts,
            reading.currentMilliAmps,
            reading.voltageMilliVolts / 1000f
        )
        DISCHARGING -> String.format(
            Locale.US,
            "소모 %.2f W (%dmA · %.2fV)",
            reading.watts,
            reading.currentMilliAmps,
            reading.voltageMilliVolts / 1000f
        )
    }
}

object BatteryPowerReader {
    fun readCurrent(context: Context, cachedBatteryIntent: Intent? = null): PowerReading {
        val intent = cachedBatteryIntent
            ?: context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return PowerReading(0f, 0, 0, false, false, false)
        val voltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        var currentMicroAmps = readViaBatteryManager(context, BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        if (currentMicroAmps == Int.MIN_VALUE) {
            currentMicroAmps = readViaBatteryManager(context, BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE)
        }
        return PowerPolicy.computeReading(currentMicroAmps, voltage, status, plugged)
    }

    private fun readViaBatteryManager(context: Context, property: Int): Int = try {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        bm?.getIntProperty(property) ?: Int.MIN_VALUE
    } catch (_: Throwable) {
        Int.MIN_VALUE
    }
}

object StatusBarWattIcon {
    private const val SIZE = 96

    fun createIcon(reading: PowerReading): Icon {
        val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (PowerPolicy.visualState(reading) == BYPASS) {
            drawPlug(canvas)
        } else {
            drawWatts(canvas, reading)
        }
        return Icon.createWithBitmap(bitmap)
    }

    private fun drawWatts(canvas: Canvas, reading: PowerReading) {
        val text = PowerPolicy.formatStatusBarText(reading)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
            textSize = 84f
        }
        val measuredWidth = paint.measureText(text)
        if (measuredWidth > 94f) {
            paint.textScaleX = 94f / measuredWidth
        }
        val baselineY = (SIZE - (paint.descent() + paint.ascent())) / 2f
        canvas.drawText(text, SIZE / 2f, baselineY, paint)
    }

    private fun drawPlug(canvas: Canvas) {
        val layer = canvas.saveLayer(0f, 0f, SIZE.toFloat(), SIZE.toFloat(), null)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        // Two crisp AC plug prongs
        canvas.drawRoundRect(27f, 6f, 40f, 36f, 5f, 5f, fill)
        canvas.drawRoundRect(56f, 6f, 69f, 36f, 5f, 5f, fill)
        // Rounded plug head
        canvas.drawRoundRect(16f, 32f, 80f, 66f, 14f, 14f, fill)
        // Cord neck & cable stem
        canvas.drawRoundRect(36f, 62f, 60f, 78f, 8f, 8f, fill)
        canvas.drawRoundRect(43f, 74f, 53f, 92f, 5f, 5f, fill)
        // Center horizontal grip cutout
        val clear = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        }
        canvas.drawRoundRect(26f, 46f, 70f, 54f, 4f, 4f, clear)
        canvas.restoreToCount(layer)
    }
}
