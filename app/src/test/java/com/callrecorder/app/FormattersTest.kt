package com.callrecorder.app

import com.callrecorder.app.data.CallType
import com.callrecorder.app.data.RecordingItem
import com.callrecorder.app.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormattersTest {

    @Test
    fun formatDuration_handlesSecondsMinutesAndHours() {
        assertEquals("00:00", Formatters.formatDuration(0L))
        assertEquals("00:45", Formatters.formatDuration(45_000L))
        assertEquals("03:07", Formatters.formatDuration(187_000L))
        assertEquals("01:02:03", Formatters.formatDuration(3_723_000L))
    }

    @Test
    fun formatFileSize_formatsBytesKilobytesAndMegabytes() {
        assertEquals("512 B", Formatters.formatFileSize(512L))
        assertEquals("2 KB", Formatters.formatFileSize(2048L))
        assertEquals("1.5 MB", Formatters.formatFileSize((1.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun buildSafeRecordingFileName_includesTypeNameNumberAndTimestamp() {
        val fileName = Formatters.buildSafeRecordingFileName(
            callType = CallType.OUTGOING,
            displayName = "أحمد العتيبي",
            phoneNumber = "+966 50-123/4567",
            timestampMillis = 1_700_000_000_000L
        )
        assertTrue(fileName.startsWith("صادرة_أحمد_العتيبي_+966501234567_"))
        assertTrue(fileName.endsWith(".m4a"))
    }

    @Test
    fun buildShareSummary_containsCallerNameNumberAndDuration() {
        val item = RecordingItem(
            id = 1L,
            displayName = "خالد",
            phoneNumber = "+966501112233",
            callType = CallType.OUTGOING,
            filePath = "/tmp/test.m4a",
            timestampMillis = 1_700_000_000_000L,
            durationMillis = 125_000L,
            fileSizeBytes = 102400L
        )
        val summary = Formatters.buildShareSummary(item)
        assertTrue(summary.contains("خالد"))
        assertTrue(summary.contains("+966501112233"))
        assertTrue(summary.contains("02:05"))
    }
}
