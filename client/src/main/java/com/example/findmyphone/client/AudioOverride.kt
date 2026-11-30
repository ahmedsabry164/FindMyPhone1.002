package com.example.findmyphone.client

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.util.Log

data class AudioSnapshot(
    val ringerMode: Int,
    val ringVolume: Int,
    val notificationVolume: Int,
    val alarmVolume: Int,
    val interruptionFilter: Int?,   // only set if we changed it
)

/**
 * Saves the user's audio state, forces loud/normal state where Android allows it, and restores it later.
 * Every call is individually guarded: without Do Not Disturb access Android throws SecurityException for
 * some changes. The alarm itself plays on STREAM_ALARM, which is independent of the ringer mode.
 */
object AudioOverride {
    private const val TAG = "AudioOverride"

    fun saveAndMaximize(ctx: Context): AudioSnapshot {
        val am = ctx.getSystemService(AudioManager::class.java)
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val hasPolicy = nm.isNotificationPolicyAccessGranted
        val oldFilter = nm.currentInterruptionFilter

        var changedFilter: Int? = null
        if (hasPolicy && oldFilter != NotificationManager.INTERRUPTION_FILTER_ALL &&
            oldFilter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN) {
            runCatching { nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL) }
                .onSuccess { changedFilter = oldFilter }
        }

        val snap = AudioSnapshot(
            am.ringerMode,
            am.getStreamVolume(AudioManager.STREAM_RING),
            am.getStreamVolume(AudioManager.STREAM_NOTIFICATION),
            am.getStreamVolume(AudioManager.STREAM_ALARM),
            changedFilter
        )

        runCatching { am.ringerMode = AudioManager.RINGER_MODE_NORMAL }
            .onFailure { Log.w(TAG, "setRingerMode refused (need DND access?): $it") }
        for (stream in intArrayOf(AudioManager.STREAM_RING, AudioManager.STREAM_NOTIFICATION, AudioManager.STREAM_ALARM)) {
            runCatching { am.setStreamVolume(stream, am.getStreamMaxVolume(stream), 0) }
                .onFailure { Log.w(TAG, "setStreamVolume($stream) refused: $it") }
        }
        return snap
    }

    fun restore(ctx: Context, s: AudioSnapshot) {
        val am = ctx.getSystemService(AudioManager::class.java)
        val nm = ctx.getSystemService(NotificationManager::class.java)
        runCatching { am.setStreamVolume(AudioManager.STREAM_ALARM, s.alarmVolume, 0) }
        runCatching { am.setStreamVolume(AudioManager.STREAM_NOTIFICATION, s.notificationVolume, 0) }
        runCatching { am.setStreamVolume(AudioManager.STREAM_RING, s.ringVolume, 0) }
        runCatching { am.ringerMode = s.ringerMode }
            .onFailure { Log.w(TAG, "restore ringer mode refused: $it") }
        s.interruptionFilter?.let { f ->
            if (nm.isNotificationPolicyAccessGranted) runCatching { nm.setInterruptionFilter(f) }
        }
    }
}
