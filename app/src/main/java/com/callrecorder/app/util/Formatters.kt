package com.callrecorder.app.util

import com.callrecorder.app.data.CallType
import com.callrecorder.app.data.RecordingItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Formatters {

    fun formatDuration(durationMillis: Long): String {
        val totalSeconds = (durationMillis / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatFileSize(bytes: Long): String {
        val safeBytes = bytes.coerceAtLeast(0L)
        return when {
            safeBytes >= 1024L * 1024L -> {
                String.format(Locale.US, "%.1f MB", safeBytes / (1024.0 * 1024.0))
            }
            safeBytes >= 1024L -> {
                String.format(Locale.US, "%.0f KB", safeBytes / 1024.0)
            }
            else -> "$safeBytes B"
        }
    }

    fun formatArabicDateTime(timestampMillis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy • hh:mm:ss a", Locale("ar"))
        return sdf.format(Date(timestampMillis))
    }

    fun formatArabicDate(timestampMillis: Long): String {
        val sdf = SimpleDateFormat("EEEE، dd MMM yyyy", Locale("ar"))
        return sdf.format(Date(timestampMillis))
    }

    fun formatArabicTime(timestampMillis: Long): String {
        val sdf = SimpleDateFormat("hh:mm:ss a", Locale("ar"))
        return sdf.format(Date(timestampMillis))
    }

    /**
     * Builds a descriptive, filesystem-safe .m4a filename containing:
     * call direction, contact name (if known), phone number, and exact call date & time.
     */
    fun buildSafeRecordingFileName(
        callType: CallType,
        displayName: String,
        phoneNumber: String,
        timestampMillis: Long
    ): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US)
        val typeTag = when (callType) {
            CallType.OUTGOING -> "صادرة"
            CallType.INCOMING -> "واردة"
            CallType.MANUAL -> "يدوي"
        }

        val sanitizedNumber = phoneNumber
            .replace(Regex("[^0-9+]"), "")
            .take(18)

        val sanitizedName = displayName
            .trim()
            .replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_")
            .trim('_')
            .take(32)

        val identityPart = buildString {
            if (sanitizedName.isNotBlank() && sanitizedName != sanitizedNumber) {
                append(sanitizedName)
                if (sanitizedNumber.isNotBlank()) {
                    append('_')
                    append(sanitizedNumber)
                }
            } else if (sanitizedNumber.isNotBlank()) {
                append(sanitizedNumber)
            } else {
                append("غير_معروف")
            }
        }

        return "${typeTag}_${identityPart}_${sdf.format(Date(timestampMillis))}.m4a"
    }

    fun buildShareSummary(item: RecordingItem): String = buildString {
        appendLine("${item.callType.labelAr}: ${item.displayName}")
        if (item.phoneNumber.isNotBlank()) {
            appendLine("الرقم: ${item.phoneNumber}")
        }
        appendLine("التاريخ والوقت: ${formatArabicDateTime(item.timestampMillis)}")
        appendLine("المدة: ${formatDuration(item.durationMillis)}")
        if (item.notes.isNotBlank()) {
            appendLine("ملاحظة: ${item.notes}")
        }
    }.trim()
}
