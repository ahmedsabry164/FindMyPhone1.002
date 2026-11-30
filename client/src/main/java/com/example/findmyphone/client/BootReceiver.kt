package com.example.findmyphone.client

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED && ClientPrefs.alwaysOn(context)) {
            runCatching {
                ContextCompat.startForegroundService(context, Intent(context, GuardService::class.java))
            }
        }
    }
}
