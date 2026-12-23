package com.callrecorder.app.data

import android.media.MediaRecorder

enum class CallType(val code: String, val labelAr: String) {
    INCOMING("INCOMING", "مكالمة واردة"),
    OUTGOING("OUTGOING", "مكالمة صادرة"),
    MANUAL("MANUAL", "تسجيل يدوي");

    companion object {
        fun fromCode(code: String?): CallType =
            entries.firstOrNull { it.code == code } ?: MANUAL
    }
}

enum class AudioSourceOption(
    val code: String,
    val labelAr: String,
    val descriptionAr: String
) {
    AUTO(
        code = "AUTO",
        labelAr = "تلقائي ذكي (موصى به)",
        descriptionAr = "يجرّب تمييز الصوت ثم الاتصال الصوتي ثم الميكروفون تلقائياً"
    ),
    VOICE_RECOGNITION(
        code = "VOICE_RECOGNITION",
        labelAr = "تمييز الصوت (VOICE_RECOGNITION)",
        descriptionAr = "الأفضل على أندرويد 10 فأحدث مع تفعيل خدمة المساعدة"
    ),
    VOICE_COMMUNICATION(
        code = "VOICE_COMMUNICATION",
        labelAr = "اتصال صوتي (VOICE_COMMUNICATION)",
        descriptionAr = "مناسب للمكالمات مع عزل الضوضاء"
    ),
    MIC(
        code = "MIC",
        labelAr = "الميكروفون (MIC)",
        descriptionAr = "يعمل على جميع الأجهزة (أوضح مع مكبر الصوت)"
    ),
    VOICE_CALL(
        code = "VOICE_CALL",
        labelAr = "خط المكالمة المباشر (VOICE_CALL)",
        descriptionAr = "قد يعمل فقط على بعض الأجهزة أو الإصدارات الأقدم"
    );

    fun toFallbackChain(): List<Int> = when (this) {
        AUTO -> listOf(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            MediaRecorder.AudioSource.MIC
        )
        VOICE_RECOGNITION -> listOf(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC
        )
        VOICE_COMMUNICATION -> listOf(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            MediaRecorder.AudioSource.MIC
        )
        MIC -> listOf(MediaRecorder.AudioSource.MIC)
        VOICE_CALL -> listOf(
            MediaRecorder.AudioSource.VOICE_CALL,
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC
        )
    }

    companion object {
        fun fromCode(code: String?): AudioSourceOption =
            entries.firstOrNull { it.code == code } ?: AUTO
    }
}

enum class AudioQualityOption(
    val code: String,
    val labelAr: String,
    val sampleRate: Int,
    val bitRate: Int
) {
    HIGH("HIGH", "عالية (128 kbps)", 44100, 128000),
    MEDIUM("MEDIUM", "متوسطة (64 kbps)", 32000, 64000),
    LOW("LOW", "اقتصادية (32 kbps)", 16000, 32000);

    companion object {
        fun fromCode(code: String?): AudioQualityOption =
            entries.firstOrNull { it.code == code } ?: HIGH
    }
}

enum class RetentionOption(
    val code: String,
    val labelAr: String,
    val days: Int?
) {
    NEVER("NEVER", "الاحتفاظ للأبد", null),
    DAYS_7("DAYS_7", "حذف الأقدم من 7 أيام", 7),
    DAYS_30("DAYS_30", "حذف الأقدم من 30 يوماً", 30),
    DAYS_90("DAYS_90", "حذف الأقدم من 90 يوماً", 90);

    companion object {
        fun fromCode(code: String?): RetentionOption =
            entries.firstOrNull { it.code == code } ?: NEVER
    }
}

data class RecordingItem(
    val id: Long = 0L,
    val displayName: String,
    val phoneNumber: String,
    val callType: CallType,
    val filePath: String,
    val timestampMillis: Long,
    val durationMillis: Long,
    val fileSizeBytes: Long,
    val isFavorite: Boolean = false,
    val notes: String = ""
)

data class RecorderSettings(
    val autoRecordEnabled: Boolean = true,
    val audioSource: AudioSourceOption = AudioSourceOption.AUTO,
    val audioQuality: AudioQualityOption = AudioQualityOption.HIGH,
    val autoSpeakerphone: Boolean = false,
    val retention: RetentionOption = RetentionOption.NEVER
)

data class LiveRecordingState(
    val isRecording: Boolean = false,
    val callType: CallType = CallType.MANUAL,
    val displayTitle: String = "",
    val phoneNumber: String = "",
    val elapsedSeconds: Long = 0L,
    val activeAudioSourceName: String = "",
    val lastError: String? = null
)
