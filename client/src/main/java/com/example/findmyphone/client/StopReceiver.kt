package com.example.findmyphone.client

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Handles the STOP action button on the alarm notification. */
class StopReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Notifications.ACTION_STOP) AlarmController.stop(context)
    }
}
