package com.example.findmyphone.client

import android.app.role.RoleManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.telephony.TelephonyManager

/**
 * Fallback detector when the call-screening role is not granted, and call-end detector in all cases.
 * Android 9+ delivers EXTRA_INCOMING_NUMBER only with READ_CALL_LOG, and often sends RINGING twice: first
 * without a number, then with it. So a number-less RINGING is evaluated after a short delay.
 */
class PhoneStateReceiver : BroadcastReceiver() {

    companion object {
        private val handler = Handler(Looper.getMainLooper())
        private var pending: Pair<Runnable, BroadcastReceiver.PendingResult>? = null

        private fun cancelPending() {
            pending?.let { (r, pr) -> handler.removeCallbacks(r); pr.finish() }
            pending = null
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val app = context.applicationContext
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE)

        if (state != TelephonyManager.EXTRA_STATE_RINGING) {
            cancelPending()
            AlarmController.onCallEndedOrAnswered(app)
            return
        }

        @Suppress("DEPRECATION")
        val number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
        if (!number.isNullOrBlank()) {
            cancelPending()
            if (CallTrigger.shouldTrigger(app, number)) AlarmController.trigger(app, "phone-state")
            return
        }

        // No number yet. If we hold the screening role, that service already decided; stop here.
        val rm = app.getSystemService(RoleManager::class.java)
        if (rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) return
        if (ClientPrefs.policy(app) == UnknownPolicy.STRICT) return

        cancelPending()
        val pr = goAsync()
        val r = Runnable {
            if (CallTrigger.shouldTrigger(app, null)) AlarmController.trigger(app, "phone-state-nonumber")
            pr.finish()
            pending = null
        }
        pending = r to pr
        handler.postDelayed(r, 2000)
    }
}
