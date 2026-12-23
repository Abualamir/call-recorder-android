package com.callrecorder.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<RecorderSettings> = _settings.asStateFlow()

    fun current(): RecorderSettings = _settings.value

    fun setAutoRecordEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_RECORD, enabled).apply()
        _settings.value = loadSettings()
    }

    fun setAudioSource(option: AudioSourceOption) {
        prefs.edit().putString(KEY_AUDIO_SOURCE, option.code).apply()
        _settings.value = loadSettings()
    }

    fun setAudioQuality(option: AudioQualityOption) {
        prefs.edit().putString(KEY_AUDIO_QUALITY, option.code).apply()
        _settings.value = loadSettings()
    }

    fun setAutoSpeakerphone(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SPEAKER, enabled).apply()
        _settings.value = loadSettings()
    }

    fun setRetention(option: RetentionOption) {
        prefs.edit().putString(KEY_RETENTION, option.code).apply()
        _settings.value = loadSettings()
    }

    private fun loadSettings(): RecorderSettings = RecorderSettings(
        autoRecordEnabled = prefs.getBoolean(KEY_AUTO_RECORD, true),
        audioSource = AudioSourceOption.fromCode(prefs.getString(KEY_AUDIO_SOURCE, null)),
        audioQuality = AudioQualityOption.fromCode(prefs.getString(KEY_AUDIO_QUALITY, null)),
        autoSpeakerphone = prefs.getBoolean(KEY_AUTO_SPEAKER, false),
        retention = RetentionOption.fromCode(prefs.getString(KEY_RETENTION, null))
    )

    companion object {
        private const val PREFS_NAME = "call_recorder_settings"
        private const val KEY_AUTO_RECORD = "auto_record_enabled"
        private const val KEY_AUDIO_SOURCE = "audio_source"
        private const val KEY_AUDIO_QUALITY = "audio_quality"
        private const val KEY_AUTO_SPEAKER = "auto_speakerphone"
        private const val KEY_RETENTION = "retention"
    }
}
