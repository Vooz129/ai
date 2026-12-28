package com.yarnloop.auto

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast

class ScanActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != GameAccessibilityService.ACTION_SCAN) return
        val service = GameAccessibilityService.instance
        if (service == null) {
            Toast.makeText(context, "Служба YarnLoop Auto выключена.", Toast.LENGTH_LONG).show()
        } else {
            service.requestScanAfterDelay()
            Toast.makeText(context, "Снимок будет сделан через 3 секунды.", Toast.LENGTH_SHORT).show()
        }
    }
}
