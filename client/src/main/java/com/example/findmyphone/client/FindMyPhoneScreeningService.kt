package com.example.findmyphone.client

import android.os.Build
import android.telecom.Call
import android.telecom.CallScreeningService
import android.util.Log

/**
 * Receives every incoming call BEFORE it rings, with a reliable caller number, and works while the app is
 * not running. Requires the user to grant ROLE_CALL_SCREENING (a "caller ID & spam app" role); it does NOT
 * require becoming the default dialer.
 *
 * Android gives roughly 5 seconds to respond. We do almost no work here and ALWAYS call respondToCall().
 * By default the call is allowed exactly as if this app were not installed.
 */
class FindMyPhoneScreeningService : CallScreeningService() {

    override fun onScreenCall(callDetails: Call.Details) {
        var response = CallResponse.Builder().build()   // allow, ring normally, log normally
        try {
            if (callDetails.callDirection == Call.Details.DIRECTION_INCOMING) {
                val number = callDetails.handle?.schemeSpecificPart
                if (CallTrigger.shouldTrigger(this, number)) {
                    AlarmController.trigger(this, "call-screening")
                    if (ClientPrefs.rejectCall(this)) {
                        // Optional, user-enabled: end the call at once (nobody answers / no voicemail),
                        // while the alarm keeps ringing until STOP is pressed.
                        response = CallResponse.Builder()
                            .setDisallowCall(true)
                            .setRejectCall(true)
                            .build()
                    }
                }
            }
        } catch (t: Throwable) {
            Log.e("Screening", "Never block a call because of an error", t)
            response = CallResponse.Builder().build()
        } finally {
            respondToCall(callDetails, response)
        }
    }
}
