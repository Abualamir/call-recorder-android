package com.callrecorder.app.service

import com.callrecorder.app.data.CallType

sealed class CallAction {
    data object None : CallAction()
    data class StartRecording(val callType: CallType, val phoneNumber: String) : CallAction()
    data class UpdateNumber(val phoneNumber: String) : CallAction()
    data object StopRecording : CallAction()
}

enum class TelephonyState {
    IDLE,
    RINGING,
    OFFHOOK
}

/**
 * Pure state machine that converts Android telephony events (from BroadcastReceiver
 * and/or TelephonyCallback) into deterministic Start / UpdateNumber / Stop actions
 * without duplicate recording triggers.
 */
class CallStateTracker {

    private var lastState: TelephonyState = TelephonyState.IDLE
    private var isIncomingCall: Boolean = false
    private var currentNumber: String = ""
    private var recordingTriggered: Boolean = false

    @Synchronized
    fun onOutgoingNumber(phoneNumber: String?): CallAction {
        val cleaned = phoneNumber?.trim().orEmpty()
        isIncomingCall = false
        if (cleaned.isNotEmpty() && cleaned != currentNumber) {
            currentNumber = cleaned
            if (recordingTriggered) {
                return CallAction.UpdateNumber(cleaned)
            }
        }
        return CallAction.None
    }

    @Synchronized
    fun onTelephonyStateChanged(newState: TelephonyState, incomingNumber: String?): CallAction {
        val cleanedNumber = incomingNumber?.trim().orEmpty()
        val numberChanged = cleanedNumber.isNotEmpty() && cleanedNumber != currentNumber
        if (numberChanged) {
            currentNumber = cleanedNumber
        }

        if (newState == lastState) {
            // Android 9+ often sends a second OFFHOOK/RINGING broadcast carrying the real phone number
            return if (recordingTriggered && numberChanged) {
                CallAction.UpdateNumber(currentNumber)
            } else {
                CallAction.None
            }
        }

        val action = when (newState) {
            TelephonyState.RINGING -> {
                isIncomingCall = true
                CallAction.None
            }
            TelephonyState.OFFHOOK -> {
                if (!recordingTriggered) {
                    recordingTriggered = true
                    val type = if (lastState == TelephonyState.RINGING || isIncomingCall) {
                        CallType.INCOMING
                    } else {
                        CallType.OUTGOING
                    }
                    CallAction.StartRecording(
                        callType = type,
                        phoneNumber = currentNumber
                    )
                } else if (numberChanged) {
                    CallAction.UpdateNumber(currentNumber)
                } else {
                    CallAction.None
                }
            }
            TelephonyState.IDLE -> {
                val shouldStop = recordingTriggered
                recordingTriggered = false
                isIncomingCall = false
                currentNumber = ""
                if (shouldStop) CallAction.StopRecording else CallAction.None
            }
        }

        lastState = newState
        return action
    }

    @Synchronized
    fun reset() {
        lastState = TelephonyState.IDLE
        isIncomingCall = false
        currentNumber = ""
        recordingTriggered = false
    }
}
