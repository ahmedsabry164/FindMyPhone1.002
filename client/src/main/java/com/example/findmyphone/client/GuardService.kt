package com.example.findmyphone.client

import android.Manifest
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

/**
 * OPTIONAL always-on mode. While this foreground service runs, the app is never "in the background", so
 * Android lets it start the alarm service instantly, and the OS is much less likely to kill the process.
 * It also watches the call state (TelephonyCallback.CallStateListener) to stop the alarm when the call ends.
 */
class GuardService : Service() {
    private var tm: TelephonyManager? = null
    private var modern: Any? = null
    private var legacy: Any? = null

    override fun onCreate() {
        super.onCreate()
        Notifications.ensureChannels(this)
        val n = Notifications.guard(this)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(Notifications.ID_GUARD, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(Notifications.ID_GUARD, n)
        }
        register()
    }

    private fun register() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE)
            != PackageManager.PERMISSION_GRANTED) return
        val t = getSystemService(TelephonyManager::class.java).also { tm = it }
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                val cb = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                    override fun onCallStateChanged(state: Int) = handle(state)
                }
                t.registerTelephonyCallback(mainExecutor, cb); modern = cb
            } else {
                @Suppress("DEPRECATION")
                val l = object : PhoneStateListener() {
                    @Deprecated("Deprecated in Java")
                    override fun onCallStateChanged(state: Int, phoneNumber: String?) = handle(state)
                }
                @Suppress("DEPRECATION")
                t.listen(l, PhoneStateListener.LISTEN_CALL_STATE); legacy = l
            }
        } catch (_: SecurityException) { }
    }

    private fun handle(state: Int) {
        if (state != TelephonyManager.CALL_STATE_RINGING) AlarmController.onCallEndedOrAnswered(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= 31) {
            (modern as? TelephonyCallback)?.let { tm?.unregisterTelephonyCallback(it) }
        } else {
            @Suppress("DEPRECATION")
            (legacy as? PhoneStateListener)?.let { tm?.listen(it, PhoneStateListener.LISTEN_NONE) }
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
