package com.yarnloop.auto

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var resultView: TextView
    private lateinit var statusView: TextView
    private val prefs by lazy { getSharedPreferences(GameAccessibilityService.PREFS, MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (18 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(pad, pad * 2, pad, pad)
        }
        fun text(s: String, size: Float = 16f) = TextView(this).apply {
            text = s; textSize = size; setPadding(0, pad / 2, 0, pad / 2)
        }
        fun button(s: String, action: () -> Unit) = Button(this).apply {
            text = s; setOnClickListener { action() }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = pad / 2 }
        }
        root.addView(text("YarnLoop Auto · Vision", 27f))
        root.addView(text("Локальное зрение · без Root", 15f))
        statusView = text("Статус: проверка службы…", 14f)
        root.addView(statusView)
        root.addView(button("1. Включить специальное разрешение") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        root.addView(button("2. Перейти к игре") {
            Toast.makeText(this, "Открой Yarn Loop. Снимок запускается кнопкой в уведомлении YarnLoop Auto.", Toast.LENGTH_LONG).show()
            moveTaskToBack(true)
        })
        root.addView(button("Разрешить уведомления для сканирования") { enableNotifications() })
        root.addView(text("Результат распознавания:", 17f))
        resultView = text("Пока нет сканирования.", 13f)
        root.addView(resultView)
        root.addView(button("Обновить статус") { refreshStatus(); refreshResult() })
        root.addView(text("Как сканировать: включи службу и уведомления, открой игру, раскрой шторку и нажми «Сканировать экран» в уведомлении YarnLoop Auto. Через 3 секунды снимок будет сохранён; вернись сюда и нажми «Обновить статус».", 13f))
        root.addView(text("Распознавание работает локально, без отправки экрана в интернет. Это компьютерное зрение, а не обученная нейросеть: сетка 3×3 приблизительная, ходы автоматически не выполняются. На Xiaomi/Redmi разреши автозапуск и отключи ограничения батареи для приложения, если MIUI отключает службу.", 13f))
        setContentView(ScrollView(this).apply { addView(root) })
        refreshStatus()
        enableNotificationsIfNeeded()
    }

    override fun onResume() { super.onResume(); if (::statusView.isInitialized) refreshStatus(); if (::resultView.isInitialized) refreshResult() }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == NOTIFICATION_PERMISSION_REQUEST && grantResults.firstOrNull() == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            GameAccessibilityService.instance?.refreshScanNotification()
            refreshStatus()
        }
    }

    private fun enableNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), NOTIFICATION_PERMISSION_REQUEST)
        }
    }

    private fun enableNotifications() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), NOTIFICATION_PERMISSION_REQUEST)
        } else {
            startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
        }
    }

    private fun refreshStatus() {
        val ready = prefs.getBoolean(GameAccessibilityService.KEY_SERVICE_READY, false)
        val notificationsAllowed = Build.VERSION.SDK_INT < 33 ||
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
        statusView.text = when {
            !ready -> "Статус: включи службу в специальных возможностях"
            !notificationsAllowed -> "Статус: разреши уведомления, чтобы сканировать игру"
            else -> "Статус: служба и уведомления включены ✓"
        }
    }

    private fun refreshResult() {
        resultView.text = prefs.getString(GameAccessibilityService.KEY_SCAN_RESULT, "Пока нет сканирования.")
    }

    companion object {
        private const val NOTIFICATION_PERMISSION_REQUEST = 41
    }
}
