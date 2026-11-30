package com.example.findmyphone.client

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat

object AlarmController {
    private const val TAG = "AlarmController"

    /** Idempotent: safe to call from the screening service AND the phone-state receiver. */
    fun trigger(ctx: Context, source: String) {
        val app = ctx.applicationContext
        if (AlarmPlayer.active) return
        Log.i(TAG, "Alarm triggered by $source")
        Notifications.ensureChannels(app)
        try {
            ContextCompat.startForegroundService(app, Intent(app, AlarmService::class.java))
        } catch (e: Exception) {
            // Android 12+ may refuse a foreground-service start from the background. Closest alternative:
            // play right now in this process and post a full-screen notification.
            Log.w(TAG, "Foreground service start refused, using in-process fallback: $e")
            AlarmPlayer.start(app)
            runCatching {
                app.getSystemService(NotificationManager::class.java)
                    .notify(Notifications.ID_ALARM, Notifications.alarm(app))
            }
        }
        showScreen(app)
    }

    /** Background activity launches are allowed only with the "display over other apps" permission. */
    fun showScreen(app: Context) {
        if (Settings.canDrawOverlays(app)) {
            runCatching {
                app.startActivity(Intent(app, AlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    fun stop(ctx: Context) {
        val app = ctx.applicationContext
        app.stopService(Intent(app, AlarmService::class.java))
        AlarmPlayer.stop(app)
        app.getSystemService(NotificationManager::class.java).cancel(Notifications.ID_ALARM)
    }

    /** Called when the phone state becomes IDLE or OFFHOOK (call ended / answered / rejected). */
    fun onCallEndedOrAnswered(ctx: Context) {
        if (AlarmPlayer.active && ClientPrefs.effectiveStopOnCallEnd(ctx) &&
            SystemClock.elapsedRealtime() - AlarmPlayer.startedAt > 1500) {
            stop(ctx)
        }
    }
}
