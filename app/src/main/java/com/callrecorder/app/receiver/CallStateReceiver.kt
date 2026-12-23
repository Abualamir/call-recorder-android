package com.callrecorder.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import com.callrecorder.app.service.CallStateCoordinator
import com.callrecorder.app.service.TelephonyState

class CallStateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return

        @Suppress("DEPRECATION")
        if (action == Intent.ACTION_NEW_OUTGOING_CALL) {
            val number = intent.getStringExtra(Intent.EXTRA_PHONE_NUMBER)
            CallStateCoordinator.onOutgoingNumber(context, number)
            return
        }

        if (action == TelephonyManager.ACTION_PHONE_STATE_CHANGED) {
            val stateStr = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
            @Suppress("DEPRECATION")
            val incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)

            val state = when (stateStr) {
                TelephonyManager.EXTRA_STATE_RINGING -> TelephonyState.RINGING
                TelephonyManager.EXTRA_STATE_OFFHOOK -> TelephonyState.OFFHOOK
                TelephonyManager.EXTRA_STATE_IDLE -> TelephonyState.IDLE
                else -> return
            }

            CallStateCoordinator.onTelephonyStateChanged(context, state, incomingNumber)
        }
    }
}
