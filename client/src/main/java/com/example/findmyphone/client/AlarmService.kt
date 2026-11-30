package com.example.findmyphone.client

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder

/** Foreground service that keeps the alarm alive while the phone is locked or the app is closed. */
class AlarmService : Service() {

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Notifications.ensureChannels(this)
        val n = Notifications.alarm(this)
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(Notifications.ID_ALARM, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(Notifications.ID_ALARM, n)
        }
        AlarmPlayer.start(this)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        AlarmPlayer.stop(this)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
