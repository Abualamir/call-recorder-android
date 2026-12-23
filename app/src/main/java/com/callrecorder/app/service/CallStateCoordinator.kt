package com.callrecorder.app.service

import android.content.Context
import com.callrecorder.app.CallRecorderApplication

/**
 * Thread-safe coordinator shared between CallStateReceiver and
 * CallRecorderAccessibilityService so whichever telephony hook fires first
 * starts/stops recording cleanly without duplicates.
 */
object CallStateCoordinator {

    private val tracker = CallStateTracker()

    fun onOutgoingNumber(context: Context, phoneNumber: String?) {
        val action = tracker.onOutgoingNumber(phoneNumber)
        dispatch(context, action)
    }

    fun onTelephonyStateChanged(context: Context, state: TelephonyState, phoneNumber: String?) {
        val action = tracker.onTelephonyStateChanged(state, phoneNumber)
        dispatch(context, action)
    }

    private fun dispatch(context: Context, action: CallAction) {
        val app = context.applicationContext as? CallRecorderApplication ?: return
        when (action) {
            is CallAction.StartRecording -> {
                if (app.settingsStore.current().autoRecordEnabled) {
                    CallRecordingService.startRecording(
                        context = app,
                        callType = action.callType,
                        phoneNumber = action.phoneNumber
                    )
                }
            }
            is CallAction.UpdateNumber -> {
                CallRecordingService.updateCallNumber(
                    context = app,
                    phoneNumber = action.phoneNumber
                )
            }
            CallAction.StopRecording -> {
                CallRecordingService.stopRecording(app)
            }
            CallAction.None -> Unit
        }
    }
}
