package com.yarnloop.auto

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Bitmap
import android.graphics.ColorSpace
import android.graphics.Path
import android.hardware.HardwareBuffer
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.accessibility.AccessibilityEvent

class GameAccessibilityService : AccessibilityService() {
    companion object {
        const val PREFS = "yarnloop_auto"
        const val KEY_SCAN_REQUEST = "scan_request"
        const val KEY_SCAN_RESULT = "scan_result"
        const val KEY_SERVICE_READY = "service_ready"
        @Volatile var instance: GameAccessibilityService? = null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY_SERVICE_READY, true).apply()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        if (prefs.getBoolean(KEY_SCAN_REQUEST, false)) {
            prefs.edit().putBoolean(KEY_SCAN_REQUEST, false).apply()
            scanScreen()
        }
    }

    fun requestScan() {
        if (Build.VERSION.SDK_INT >= 30) scanScreen()
    }

    private fun scanScreen() {
        if (Build.VERSION.SDK_INT < 30) {
            saveResult("Для сканирования нужен Android 11 или новее.")
            return
        }
        takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
            override fun onSuccess(screenshot: ScreenshotResult) {
                val bitmap = try {
                    Bitmap.wrapHardwareBuffer(screenshot.hardwareBuffer, screenshot.colorSpace)
                        ?.copy(Bitmap.Config.ARGB_8888, false)
                } catch (_: Exception) { null }
                screenshot.hardwareBuffer.close()
                if (bitmap == null) {
                    saveResult("Не удалось прочитать кадр экрана.")
                    return
                }
                val observations = BoardVision.inspect(bitmap)
                bitmap.recycle()
                val report = observations.joinToString("\n") {
                    "Ряд ${it.row}, место ${it.column}: ${it.color} (${(it.confidence * 100).toInt()}%)"
                }
                saveResult(report)
            }
            override fun onFailure(errorCode: Int) {
                saveResult("Ошибка снимка экрана: $errorCode. Проверь разрешение службы.")
            }
        })
    }

    private fun saveResult(value: String) {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_SCAN_RESULT, value).apply()
    }

    fun tap(x: Float, y: Float, callback: ((Boolean) -> Unit)? = null) {
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 90))
            .build()
        dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) { callback?.invoke(true) }
            override fun onCancelled(gestureDescription: GestureDescription?) { callback?.invoke(false) }
        }, Handler(Looper.getMainLooper()))
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        instance = null
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY_SERVICE_READY, false).apply()
        super.onDestroy()
    }
}
