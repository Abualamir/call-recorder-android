package com.callrecorder.app.service

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.MediaRecorder
import android.os.Build
import android.os.Environment
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.callrecorder.app.CallRecorderApplication
import com.callrecorder.app.MainActivity
import com.callrecorder.app.data.CallType
import com.callrecorder.app.data.LiveRecordingState
import com.callrecorder.app.data.RecordingItem
import com.callrecorder.app.util.ContactAndLogResolver
import com.callrecorder.app.util.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

class CallRecordingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var mediaRecorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var recordingStartMillis: Long = 0L
    private var currentCallType: CallType = CallType.MANUAL
    private var currentPhoneNumber: String = ""
    private var currentDisplayTitle: String = ""
    private var tickerJob: Job? = null
    private var isCurrentlyRecording: Boolean = false

    private var modifiedSpeakerphone: Boolean = false
    private var previousSpeakerphoneState: Boolean = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val callType = CallType.fromCode(intent.getStringExtra(EXTRA_CALL_TYPE))
                val phoneNumber = intent.getStringExtra(EXTRA_PHONE_NUMBER).orEmpty()
                startRecordingSession(callType, phoneNumber)
            }
            ACTION_UPDATE_CALL_INFO -> {
                val phoneNumber = intent.getStringExtra(EXTRA_PHONE_NUMBER).orEmpty().trim()
                if (isCurrentlyRecording && phoneNumber.isNotBlank()) {
                    updateActiveCallerInfo(phoneNumber)
                }
            }
            ACTION_STOP -> {
                stopRecordingSession()
            }
        }
        return START_NOT_STICKY
    }

    private fun updateActiveCallerInfo(phoneNumber: String) {
        currentPhoneNumber = phoneNumber
        val contactName = ContactAndLogResolver.lookupContactName(this, phoneNumber)
        currentDisplayTitle = when {
            !contactName.isNullOrBlank() -> contactName
            else -> phoneNumber
        }
        RecordingStateHolder.update { state ->
            if (state.isRecording) {
                state.copy(
                    displayTitle = currentDisplayTitle,
                    phoneNumber = currentPhoneNumber
                )
            } else {
                state
            }
        }
    }

    private fun startRecordingSession(callType: CallType, phoneNumber: String) {
        if (isCurrentlyRecording) {
            if (phoneNumber.isNotBlank() && currentPhoneNumber.isBlank()) {
                updateActiveCallerInfo(phoneNumber.trim())
            }
            return
        }

        val hasMicPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasMicPermission) {
            RecordingStateHolder.update {
                it.copy(
                    isRecording = false,
                    lastError = "يرجى منح صلاحية الميكروفون للبدء بالتسجيل"
                )
            }
            stopSelf()
            return
        }

        val app = application as CallRecorderApplication
        val settings = app.settingsStore.current()

        currentCallType = callType
        currentPhoneNumber = phoneNumber.trim()
        val contactName = ContactAndLogResolver.lookupContactName(this, currentPhoneNumber)
        currentDisplayTitle = when {
            !contactName.isNullOrBlank() -> contactName
            currentPhoneNumber.isNotBlank() -> currentPhoneNumber
            callType == CallType.MANUAL -> "تسجيل صوتي يدوي"
            else -> callType.labelAr
        }

        // Completely silent foreground notification (never plays any tone/alert to either party)
        val initialNotification = buildSilentNotification(
            title = "جاري التسجيل • $currentDisplayTitle",
            text = "00:00"
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                initialNotification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, initialNotification)
        }

        val nowMillis = System.currentTimeMillis()
        val recordingsDir = resolveRecordingsDir()
        val tempFileName = Formatters.buildSafeRecordingFileName(
            callType = callType,
            displayName = currentDisplayTitle,
            phoneNumber = currentPhoneNumber,
            timestampMillis = nowMillis
        )
        val targetFile = File(recordingsDir, tempFileName)

        if (callType != CallType.MANUAL && settings.autoSpeakerphone) {
            enableSpeakerphoneTemporarily()
        }

        val sourcesToTry = if (callType == CallType.MANUAL) {
            listOf(MediaRecorder.AudioSource.MIC)
        } else {
            settings.audioSource.toFallbackChain()
        }

        var startedSource: Int? = null
        var lastException: Exception? = null

        for (source in sourcesToTry) {
            val recorder = createMediaRecorder()
            try {
                recorder.setAudioSource(source)
                recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                recorder.setAudioSamplingRate(settings.audioQuality.sampleRate)
                recorder.setAudioEncodingBitRate(settings.audioQuality.bitRate)
                recorder.setOutputFile(targetFile.absolutePath)
                recorder.prepare()
                recorder.start()

                mediaRecorder = recorder
                startedSource = source
                break
            } catch (e: Exception) {
                lastException = e
                runCatching { recorder.reset() }
                runCatching { recorder.release() }
                runCatching { if (targetFile.exists()) targetFile.delete() }
            }
        }

        if (startedSource == null) {
            restoreSpeakerphoneIfNeeded()
            RecordingStateHolder.update {
                LiveRecordingState(
                    isRecording = false,
                    lastError = "تعذر بدء التسجيل (${lastException?.localizedMessage ?: "مصدر الصوت غير متاح"})"
                )
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        outputFile = targetFile
        recordingStartMillis = nowMillis
        isCurrentlyRecording = true

        val sourceLabel = audioSourceLabel(startedSource)
        RecordingStateHolder.update {
            LiveRecordingState(
                isRecording = true,
                callType = currentCallType,
                displayTitle = currentDisplayTitle,
                phoneNumber = currentPhoneNumber,
                elapsedSeconds = 0L,
                activeAudioSourceName = sourceLabel,
                lastError = null
            )
        }

        startDurationTicker()
    }

    private fun startDurationTicker() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            while (isActive && isCurrentlyRecording) {
                val elapsedSec = ((System.currentTimeMillis() - recordingStartMillis) / 1000L)
                    .coerceAtLeast(0L)
                RecordingStateHolder.update { state ->
                    if (state.isRecording) state.copy(elapsedSeconds = elapsedSec) else state
                }
                val formatted = Formatters.formatDuration(elapsedSec * 1000L)
                nm.notify(
                    NOTIFICATION_ID,
                    buildSilentNotification(
                        title = "جاري التسجيل • $currentDisplayTitle",
                        text = formatted
                    )
                )
                delay(1000L)
            }
        }
    }

    private fun stopRecordingSession() {
        if (!isCurrentlyRecording) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        isCurrentlyRecording = false
        tickerJob?.cancel()
        tickerJob = null

        val durationMillis = (System.currentTimeMillis() - recordingStartMillis).coerceAtLeast(0L)
        val rawFile = outputFile
        val initialCallType = currentCallType
        val initialNumber = currentPhoneNumber
        val initialTitle = currentDisplayTitle
        val startTime = recordingStartMillis

        val recorder = mediaRecorder
        mediaRecorder = null
        outputFile = null

        var stopSucceeded = false
        if (recorder != null) {
            runCatching {
                recorder.stop()
                stopSucceeded = true
            }
            runCatching { recorder.reset() }
            runCatching { recorder.release() }
        }

        restoreSpeakerphoneIfNeeded()
        RecordingStateHolder.update { LiveRecordingState(isRecording = false) }
        stopForeground(STOP_FOREGROUND_REMOVE)

        serviceScope.launch {
            val app = application as CallRecorderApplication
            if (stopSucceeded && rawFile != null && rawFile.exists() && rawFile.length() > 0L) {
                var resolvedCallType = initialCallType
                var resolvedNumber = initialNumber
                var resolvedTimestamp = startTime
                var cachedLogName: String? = null

                if (initialCallType != CallType.MANUAL) {
                    // Poll CallLog briefly because Android commits outgoing/incoming entries
                    // shortly after IDLE (up to ~1.8s on some OEM devices).
                    for (attempt in 0 until 3) {
                        delay(if (attempt == 0) 600L else 600L)
                        val entry = ContactAndLogResolver.lookupMatchingCallLog(
                            context = this@CallRecordingService,
                            recordingStartMillis = startTime
                        )
                        if (entry != null) {
                            if (resolvedNumber.isBlank() && entry.number.isNotBlank()) {
                                resolvedNumber = entry.number
                            }
                            if (cachedLogName.isNullOrBlank() && !entry.cachedName.isNullOrBlank()) {
                                cachedLogName = entry.cachedName
                            }
                            entry.callType?.let { resolvedCallType = it }
                            if (entry.timestampMillis > 0L) {
                                resolvedTimestamp = entry.timestampMillis
                            }
                            break
                        }
                    }
                }

                val resolvedContact = ContactAndLogResolver.lookupContactName(
                    this@CallRecordingService,
                    resolvedNumber
                ) ?: cachedLogName

                val finalDisplayName = when {
                    !resolvedContact.isNullOrBlank() -> resolvedContact
                    resolvedNumber.isNotBlank() -> resolvedNumber
                    else -> initialTitle.ifBlank { resolvedCallType.labelAr }
                }

                // Rename file on disk so the .m4a filename itself carries caller name, number, and call time
                val finalFile = renameFileWithResolvedMetadata(
                    originalFile = rawFile,
                    callType = resolvedCallType,
                    displayName = finalDisplayName,
                    phoneNumber = resolvedNumber,
                    timestampMillis = resolvedTimestamp
                )

                app.recordingsDatabase.insert(
                    RecordingItem(
                        displayName = finalDisplayName,
                        phoneNumber = resolvedNumber,
                        callType = resolvedCallType,
                        filePath = finalFile.absolutePath,
                        timestampMillis = resolvedTimestamp,
                        durationMillis = durationMillis,
                        fileSizeBytes = finalFile.length(),
                        isFavorite = false,
                        notes = ""
                    )
                )

                val retentionDays = app.settingsStore.current().retention.days
                if (retentionDays != null) {
                    app.recordingsDatabase.purgeOlderThanDays(retentionDays)
                }
            } else if (rawFile != null && rawFile.exists()) {
                runCatching { rawFile.delete() }
            }

            stopSelf()
        }
    }

    private fun renameFileWithResolvedMetadata(
        originalFile: File,
        callType: CallType,
        displayName: String,
        phoneNumber: String,
        timestampMillis: Long
    ): File {
        val parent = originalFile.parentFile ?: return originalFile
        val desiredName = Formatters.buildSafeRecordingFileName(
            callType = callType,
            displayName = displayName,
            phoneNumber = phoneNumber,
            timestampMillis = timestampMillis
        )
        if (originalFile.name == desiredName) return originalFile

        var candidate = File(parent, desiredName)
        if (candidate.exists()) {
            val base = desiredName.removeSuffix(".m4a")
            candidate = File(parent, "${base}_${System.currentTimeMillis() % 1000}.m4a")
        }
        return if (originalFile.renameTo(candidate)) candidate else originalFile
    }

    private fun createMediaRecorder(): MediaRecorder {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(this)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
    }

    private fun resolveRecordingsDir(): File {
        val externalDir = getExternalFilesDir(Environment.DIRECTORY_RECORDINGS)
        val dir = externalDir ?: File(filesDir, "recordings")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    @Suppress("DEPRECATION")
    private fun enableSpeakerphoneTemporarily() {
        runCatching {
            val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            previousSpeakerphoneState = audioManager.isSpeakerphoneOn
            if (!previousSpeakerphoneState) {
                audioManager.isSpeakerphoneOn = true
                modifiedSpeakerphone = true
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun restoreSpeakerphoneIfNeeded() {
        if (!modifiedSpeakerphone) return
        runCatching {
            val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            audioManager.isSpeakerphoneOn = previousSpeakerphoneState
        }
        modifiedSpeakerphone = false
    }

    private fun buildSilentNotification(title: String, text: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, CallRecordingService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CallRecorderApplication.RECORDING_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setDefaults(0)
            .setSound(null)
            .setVibrate(null)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(contentPendingIntent)
            .addAction(
                android.R.drawable.ic_media_pause,
                "إيقاف التسجيل",
                stopPendingIntent
            )
            .build()
    }

    private fun audioSourceLabel(source: Int): String = when (source) {
        MediaRecorder.AudioSource.VOICE_RECOGNITION -> "تمييز الصوت"
        MediaRecorder.AudioSource.VOICE_COMMUNICATION -> "اتصال صوتي"
        MediaRecorder.AudioSource.VOICE_CALL -> "خط المكالمة"
        else -> "الميكروفون"
    }

    override fun onDestroy() {
        if (isCurrentlyRecording) {
            stopRecordingSession()
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 4101
        const val ACTION_START = "com.callrecorder.app.action.START_RECORDING"
        const val ACTION_UPDATE_CALL_INFO = "com.callrecorder.app.action.UPDATE_CALL_INFO"
        const val ACTION_STOP = "com.callrecorder.app.action.STOP_RECORDING"
        const val EXTRA_CALL_TYPE = "extra_call_type"
        const val EXTRA_PHONE_NUMBER = "extra_phone_number"

        fun startRecording(context: Context, callType: CallType, phoneNumber: String = "") {
            val intent = Intent(context, CallRecordingService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_CALL_TYPE, callType.code)
                putExtra(EXTRA_PHONE_NUMBER, phoneNumber)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun updateCallNumber(context: Context, phoneNumber: String) {
            if (phoneNumber.isBlank()) return
            val intent = Intent(context, CallRecordingService::class.java).apply {
                action = ACTION_UPDATE_CALL_INFO
                putExtra(EXTRA_PHONE_NUMBER, phoneNumber)
            }
            runCatching { context.startService(intent) }
        }

        fun stopRecording(context: Context) {
            val intent = Intent(context, CallRecordingService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }
    }
}
