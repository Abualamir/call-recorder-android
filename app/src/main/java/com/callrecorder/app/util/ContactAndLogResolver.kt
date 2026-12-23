package com.callrecorder.app.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CallLog
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.callrecorder.app.data.CallType

data class RecentCallLogEntry(
    val number: String,
    val cachedName: String?,
    val callType: CallType?,
    val timestampMillis: Long
)

object ContactAndLogResolver {

    fun lookupContactName(context: Context, phoneNumber: String): String? {
        if (phoneNumber.isBlank()) return null
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return null

        return runCatching {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(phoneNumber)
            )
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0)?.takeIf { it.isNotBlank() }
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    /**
     * Looks up the most recent CallLog entry that started near [recordingStartMillis]
     * (within a 30-second window before start up to now). This captures the exact dialed
     * or received number, cached contact name, call direction, and timestamp even on
     * Android 10–15 where PHONE_STATE broadcasts redact outgoing numbers.
     */
    fun lookupMatchingCallLog(
        context: Context,
        recordingStartMillis: Long
    ): RecentCallLogEntry? {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALL_LOG
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return null

        val minTime = (recordingStartMillis - 30_000L).coerceAtLeast(0L)
        return runCatching {
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(
                    CallLog.Calls.NUMBER,
                    CallLog.Calls.CACHED_NAME,
                    CallLog.Calls.TYPE,
                    CallLog.Calls.DATE
                ),
                "${CallLog.Calls.DATE} >= ?",
                arrayOf(minTime.toString()),
                "${CallLog.Calls.DATE} DESC"
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val number = cursor.getString(0)?.trim().orEmpty()
                    val cachedName = cursor.getString(1)?.trim()?.takeIf { it.isNotBlank() }
                    val rawType = cursor.getInt(2)
                    val dateMillis = cursor.getLong(3)

                    val mappedType = when (rawType) {
                        CallLog.Calls.OUTGOING_TYPE -> CallType.OUTGOING
                        CallLog.Calls.INCOMING_TYPE,
                        CallLog.Calls.MISSED_TYPE,
                        CallLog.Calls.REJECTED_TYPE -> CallType.INCOMING
                        else -> null
                    }

                    if (number.isNotBlank() || !cachedName.isNullOrBlank()) {
                        RecentCallLogEntry(
                            number = number,
                            cachedName = cachedName,
                            callType = mappedType,
                            timestampMillis = dateMillis
                        )
                    } else {
                        null
                    }
                } else {
                    null
                }
            }
        }.getOrNull()
    }
}
