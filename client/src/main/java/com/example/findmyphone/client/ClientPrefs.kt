package com.example.findmyphone.client

import android.content.Context

/** What to do when the caller number is NOT available or does not match. */
enum class UnknownPolicy { STRICT, HIDDEN_NUMBER, ANY_CALL }

/** All settings are stored only on this phone, in app-private storage. Nothing is transmitted. */
object ClientPrefs {
    private fun sp(c: Context) =
        c.applicationContext.getSharedPreferences("client_prefs", Context.MODE_PRIVATE)

    fun authorized(c: Context): String = sp(c).getString("authorized", "") ?: ""
    fun policy(c: Context): UnknownPolicy =
        runCatching { UnknownPolicy.valueOf(sp(c).getString("policy", "STRICT")!!) }
            .getOrDefault(UnknownPolicy.STRICT)
    fun stopOnCallEnd(c: Context) = sp(c).getBoolean("stop_on_call_end", true)
    fun rejectCall(c: Context) = sp(c).getBoolean("reject_call", false)
    fun alwaysOn(c: Context) = sp(c).getBoolean("always_on", false)

    /** If the call is rejected by us, "stop when call ends" would stop the alarm instantly. */
    fun effectiveStopOnCallEnd(c: Context) = stopOnCallEnd(c) && !rejectCall(c)

    fun save(c: Context, number: String, policy: UnknownPolicy, stopOnEnd: Boolean,
             reject: Boolean, alwaysOn: Boolean) {
        sp(c).edit()
            .putString("authorized", number)
            .putString("policy", policy.name)
            .putBoolean("stop_on_call_end", stopOnEnd)
            .putBoolean("reject_call", reject)
            .putBoolean("always_on", alwaysOn)
            .apply()
    }
}
