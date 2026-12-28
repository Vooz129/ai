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
        root.addView(text("YarnLoop Auto AI", 27f))
        root.addView(text("Локальное зрение · без Root", 15f))
        statusView = text("Статус: проверка службы…", 14f)
        root.addView(statusView)
        root.addView(button("1. Включить специальное разрешение") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        root.addView(button("2. Открыть Yarn Loop") {
            Toast.makeText(this, "Открой игру, затем вернись сюда для сканирования.", Toast.LENGTH_LONG).show()
            moveTaskToBack(true)
        })
        root.addView(button("3. Сканировать экран игры") {
            if (Build.VERSION.SDK_INT < 30) {
                resultView.text = "Для сканирования требуется Android 11+."
            } else if (GameAccessibilityService.instance == null) {
                resultView.text = "Сначала включи YarnLoop Auto в специальных возможностях."
            } else {
                resultView.text = "Анализирую цвета катушек…"
                GameAccessibilityService.instance?.requestScan()
                resultView.postDelayed({ refreshResult() }, 900)
                resultView.postDelayed({ refreshResult() }, 1800)
            }
        })
        root.addView(text("Результат распознавания:", 17f))
        resultView = text("Пока нет сканирования.", 13f)
        root.addView(resultView)
        root.addView(button("Обновить статус") { refreshStatus(); refreshResult() })
        root.addView(text("Важно: это сборка для проверки зрения. Она распознаёт предполагаемые цвета 3×3 катушек, но пока не нажимает их автоматически: правила очереди и условия безопасного хода ещё нужно откалибровать на нескольких уровнях. Не запускай автоматические ходы вслепую.", 13f))
        setContentView(root)
        refreshStatus()
    }

    override fun onResume() { super.onResume(); if (::statusView.isInitialized) refreshStatus(); if (::resultView.isInitialized) refreshResult() }

    private fun refreshStatus() {
        val ready = prefs.getBoolean(GameAccessibilityService.KEY_SERVICE_READY, false)
        statusView.text = if (ready) "Статус: служба включена ✓" else "Статус: служба не включена"
    }

    private fun refreshResult() {
        resultView.text = prefs.getString(GameAccessibilityService.KEY_SCAN_RESULT, "Пока нет сканирования.")
    }
}
