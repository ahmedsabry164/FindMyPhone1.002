package com.example.findmyphone.client

import android.content.Context
import android.telephony.PhoneNumberUtils

object NumberMatcher {
    fun digits(s: String?): String = s?.filter { it.isDigit() } ?: ""

    /**
     * Compares two phone numbers written in any format: "+20 101 234 5678", "0101-234-5678",
     * "00201012345678" all match. Uses Android's own comparison first, then falls back to comparing
     * the last 9 digits (handles country code vs. trunk prefix "0"). Numbers shorter than 7 digits never match.
     */
    fun matches(context: Context, a: String?, b: String?): Boolean {
        val da = digits(a); val db = digits(b)
        if (da.length < 7 || db.length < 7) return false
        if (runCatching { PhoneNumberUtils.compare(context, a, b) }.getOrDefault(false)) return true
        return da.takeLast(9) == db.takeLast(9)
    }
}

object CallTrigger {
    /** [number] is null/blank when the platform did not expose the caller number. */
    fun shouldTrigger(ctx: Context, number: String?): Boolean {
        val authorized = ClientPrefs.authorized(ctx)
        if (authorized.isBlank()) return false           // setup not completed
        val policy = ClientPrefs.policy(ctx)
        if (policy == UnknownPolicy.ANY_CALL) return true
        if (number.isNullOrBlank()) return policy == UnknownPolicy.HIDDEN_NUMBER
        return NumberMatcher.matches(ctx, number, authorized)
    }
}
