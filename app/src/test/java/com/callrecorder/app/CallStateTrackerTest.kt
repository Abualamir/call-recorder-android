package com.callrecorder.app

import com.callrecorder.app.data.CallType
import com.callrecorder.app.service.CallAction
import com.callrecorder.app.service.CallStateTracker
import com.callrecorder.app.service.TelephonyState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CallStateTrackerTest {

    @Test
    fun incomingCall_answeredAndEnded_startsAndStopsOnce() {
        val tracker = CallStateTracker()

        assertEquals(
            CallAction.None,
            tracker.onTelephonyStateChanged(TelephonyState.RINGING, "+966501234567")
        )

        val start = tracker.onTelephonyStateChanged(TelephonyState.OFFHOOK, null)
        assertTrue(start is CallAction.StartRecording)
        start as CallAction.StartRecording
        assertEquals(CallType.INCOMING, start.callType)
        assertEquals("+966501234567", start.phoneNumber)

        // Duplicate OFFHOOK with same number must not trigger duplicate start or update
        assertEquals(
            CallAction.None,
            tracker.onTelephonyStateChanged(TelephonyState.OFFHOOK, "+966501234567")
        )

        assertEquals(
            CallAction.StopRecording,
            tracker.onTelephonyStateChanged(TelephonyState.IDLE, null)
        )

        // Duplicate IDLE broadcast must not trigger duplicate stop
        assertEquals(
            CallAction.None,
            tracker.onTelephonyStateChanged(TelephonyState.IDLE, null)
        )
    }

    @Test
    fun outgoingCall_secondOffhookBroadcastWithNumber_emitsUpdateNumber() {
        val tracker = CallStateTracker()

        // First OFFHOOK arrives without number (typical on Android 10+)
        val start = tracker.onTelephonyStateChanged(TelephonyState.OFFHOOK, null)
        assertEquals(CallAction.StartRecording(CallType.OUTGOING, ""), start)

        // Second OFFHOOK broadcast delivers the dialed number
        val update = tracker.onTelephonyStateChanged(TelephonyState.OFFHOOK, "+966559998877")
        assertEquals(CallAction.UpdateNumber("+966559998877"), update)

        assertEquals(
            CallAction.StopRecording,
            tracker.onTelephonyStateChanged(TelephonyState.IDLE, null)
        )
    }

    @Test
    fun incomingCall_missed_doesNotStartOrStop() {
        val tracker = CallStateTracker()

        assertEquals(
            CallAction.None,
            tracker.onTelephonyStateChanged(TelephonyState.RINGING, "0550000000")
        )
        assertEquals(
            CallAction.None,
            tracker.onTelephonyStateChanged(TelephonyState.IDLE, null)
        )
    }

    @Test
    fun outgoingCall_recordsWithOutgoingTypeAndNumber() {
        val tracker = CallStateTracker()
        tracker.onOutgoingNumber("0509876543")

        val start = tracker.onTelephonyStateChanged(TelephonyState.OFFHOOK, null)
        assertEquals(
            CallAction.StartRecording(CallType.OUTGOING, "0509876543"),
            start
        )

        assertEquals(
            CallAction.StopRecording,
            tracker.onTelephonyStateChanged(TelephonyState.IDLE, null)
        )
    }
}
