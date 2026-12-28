package com.yarnloop.auto

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Path
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.accessibility.AccessibilityEvent

class GameAccessibilityService : AccessibilityService() {
    companion object {
        const val PREFS = "yarnloop_auto"
        const val KEY_SCAN_RESULT = "scan_result"
        const val KEY_SERVICE_READY = "service_ready"
        const val SCAN_IN_PROGRESS = "Сканирование…"
        const val ACTION_SCAN = "com.yarnloop.auto.SCAN_SCREEN"
        private const val NOTIFICATION_CHANNEL = "screen_scanner"
        private const val NOTIFICATION_ID = 1
        @Volatile var instance: GameAccessibilityService? = null
    }

    private var scanInProgress = false
    private val handler = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY_SERVICE_READY, true).apply()
        showScanNotification()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    fun requestScan(): Boolean {
        if (Build.VERSION.SDK_INT < 30) {
            saveResult("Снимок экрана доступен начиная с Android 11.")
            return false
        }
        if (scanInProgress) return false

        scanInProgress = true
        saveResult(SCAN_IN_PROGRESS)
        try {
            takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
                override fun onSuccess(screenshot: ScreenshotResult) {
                    val buffer = screenshot.hardwareBuffer
                    var bitmap: Bitmap? = null
                    val report = try {
                        val hardwareBitmap = Bitmap.wrapHardwareBuffer(buffer, screenshot.colorSpace)
                        bitmap = hardwareBitmap?.copy(Bitmap.Config.ARGB_8888, false)
                        if (bitmap == null) {
                            "Не удалось преобразовать снимок экрана."
                        } else {
                            BoardVision.inspect(bitmap!!).joinToString("\n") {
                                "Ряд ${it.row}, место ${it.column}: ${it.color} (${(it.confidence * 100).toInt()}%)"
                            }
                        }
                    } catch (error: RuntimeException) {
                        "Не удалось обработать снимок: ${error.localizedMessage ?: "ошибка изображения"}"
                    } finally {
                        bitmap?.recycle()
                        buffer.close()
                    }
                    finishScan(report)
                }

                override fun onFailure(errorCode: Int) {
                    finishScan("Снимок не получен (код $errorCode). Проверь разрешение службы и видимость игры.")
                }
            })
        } catch (error: SecurityException) {
            finishScan("Нет разрешения на снимок экрана. Перезапусти службу специальных возможностей.")
        } catch (error: IllegalStateException) {
            finishScan("Служба снимка экрана временно недоступна. Закрой другие программы записи экрана и повтори.")
        }
        return true
    }

    fun requestScanAfterDelay() {
        handler.postDelayed({ requestScan() }, 3_000L)
    }

    fun refreshScanNotification() {
        showScanNotification()
    }

    private fun showScanNotification() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return

        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(
                    NOTIFICATION_CHANNEL,
                    "Сканирование YarnLoop",
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }
        val action = Intent(this, ScanActionReceiver::class.java).setAction(ACTION_SCAN)
        val pendingAction = PendingIntent.getBroadcast(
            this,
            0,
            action,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = Notification.Builder(this, NOTIFICATION_CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("YarnLoop Auto")
            .setContentText("Открой игру и нажми «Сканировать экран»")
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_camera, "Сканировать экран", pendingAction)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun finishScan(result: String) {
        saveResult(result)
        scanInProgress = false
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
        handler.removeCallbacksAndMessages(null)
        getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
        instance = null
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY_SERVICE_READY, false).apply()
        super.onDestroy()
    }
}
