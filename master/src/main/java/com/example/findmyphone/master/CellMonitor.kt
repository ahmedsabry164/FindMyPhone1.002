package com.example.findmyphone.master

import android.content.Context
import android.os.Build
import android.telephony.PhoneStateListener
import android.telephony.ServiceState
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager

/**
 * Watches the cellular call state and cellular service state (no internet involved).
 * Requires READ_PHONE_STATE to be granted before start().
 */
class CellMonitor(
    private val context: Context,
    private val onChange: (callState: Int, inService: Boolean) -> Unit
) {
    private val tm = context.getSystemService(TelephonyManager::class.java)
    private var callState = TelephonyManager.CALL_STATE_IDLE
    private var inService = true
    private var modernCallback: Any? = null
    private var legacyListener: Any? = null

    private fun push() = onChange(callState, inService)

    fun start() {
        if (Build.VERSION.SDK_INT >= 31) {
            val cb = object : TelephonyCallback(),
                TelephonyCallback.CallStateListener,
                TelephonyCallback.ServiceStateListener {
                override fun onCallStateChanged(state: Int) {
                    callState = state; push()
                }
                override fun onServiceStateChanged(serviceState: ServiceState) {
                    inService = serviceState.state == ServiceState.STATE_IN_SERVICE; push()
                }
            }
            tm.registerTelephonyCallback(context.mainExecutor, cb)
            modernCallback = cb
        } else {
            @Suppress("DEPRECATION")
            val l = object : PhoneStateListener() {
                @Deprecated("Deprecated in Java")
                override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                    callState = state; push()
                }
                @Deprecated("Deprecated in Java")
                override fun onServiceStateChanged(serviceState: ServiceState?) {
                    inService = serviceState?.state == ServiceState.STATE_IN_SERVICE; push()
                }
            }
            @Suppress("DEPRECATION")
            tm.listen(l, PhoneStateListener.LISTEN_CALL_STATE or PhoneStateListener.LISTEN_SERVICE_STATE)
            legacyListener = l
        }
    }

    fun stop() {
        if (Build.VERSION.SDK_INT >= 31) {
            (modernCallback as? TelephonyCallback)?.let { tm.unregisterTelephonyCallback(it) }
        } else {
            @Suppress("DEPRECATION")
            (legacyListener as? PhoneStateListener)?.let { tm.listen(it, PhoneStateListener.LISTEN_NONE) }
        }
        modernCallback = null
        legacyListener = null
    }
}
