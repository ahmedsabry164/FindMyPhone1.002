package com.example.findmyphone.client

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.util.Log

/** Plays the looping alarm on STREAM_ALARM (bypasses Silent/Vibrate ringer modes) and vibrates. */
object AlarmPlayer {
    const val ACTION_STOPPED = "com.example.findmyphone.client.ALARM_STOPPED"
    private const val TAG = "AlarmPlayer"

    @Volatile var active = false
        private set
    @Volatile var startedAt = 0L
        private set
    private var player: MediaPlayer? = null
    private var snapshot: AudioSnapshot? = null

    @Synchronized
    fun start(ctx: Context) {
        if (active) return
        val app = ctx.applicationContext
        active = true
        startedAt = SystemClock.elapsedRealtime()
        snapshot = AudioOverride.saveAndMaximize(app)
        player = createPlayer(app)
        runCatching {
            val v = app.getSystemService(Vibrator::class.java)
            v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 400), 0))
        }
    }

    private fun createPlayer(ctx: Context): MediaPlayer? {
        val candidates = listOfNotNull(
            RingtoneManager.getActualDefaultRingtoneUri(ctx, RingtoneManager.TYPE_ALARM),
            Settings.System.DEFAULT_ALARM_ALERT_URI,
            RingtoneManager.getActualDefaultRingtoneUri(ctx, RingtoneManager.TYPE_RINGTONE),
            Settings.System.DEFAULT_RINGTONE_URI,
        )
        for (uri: Uri in candidates) {
            try {
                return MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    setDataSource(ctx, uri)
                    isLooping = true
                    setWakeMode(ctx, PowerManager.PARTIAL_WAKE_LOCK)
                    prepare()
                    start()
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Could not play $uri: $t")
            }
        }
        return null
    }

    @Synchronized
    fun stop(ctx: Context) {
        if (!active) return
        val app = ctx.applicationContext
        active = false
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        runCatching { app.getSystemService(Vibrator::class.java).cancel() }
        snapshot?.let { AudioOverride.restore(app, it) }
        snapshot = null
        app.sendBroadcast(Intent(ACTION_STOPPED).setPackage(app.packageName))
    }
}
