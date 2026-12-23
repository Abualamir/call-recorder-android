package com.callrecorder.app.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.callrecorder.app.CallRecorderApplication
import com.callrecorder.app.data.AudioQualityOption
import com.callrecorder.app.data.AudioSourceOption
import com.callrecorder.app.data.CallType
import com.callrecorder.app.data.LiveRecordingState
import com.callrecorder.app.data.RecorderSettings
import com.callrecorder.app.data.RecordingItem
import com.callrecorder.app.data.RetentionOption
import com.callrecorder.app.player.AudioPlayerController
import com.callrecorder.app.player.PlaybackUiState
import com.callrecorder.app.service.CallRecordingService
import com.callrecorder.app.service.RecordingStateHolder
import com.callrecorder.app.util.AppReadinessStatus
import com.callrecorder.app.util.PermissionUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.io.File

enum class RecordingFilter(val labelAr: String) {
    ALL("الكل"),
    INCOMING("الواردة"),
    OUTGOING("الصادرة"),
    MANUAL("يدوي"),
    FAVORITES("المفضلة")
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as CallRecorderApplication
    private val db = app.recordingsDatabase
    private val settingsStore = app.settingsStore

    val audioPlayer = AudioPlayerController(viewModelScope)
    val playbackState: StateFlow<PlaybackUiState> = audioPlayer.state
    val liveRecordingState: StateFlow<LiveRecordingState> = RecordingStateHolder.state
    val settings: StateFlow<RecorderSettings> = settingsStore.settings
    val allRecordings: StateFlow<List<RecordingItem>> = db.recordings

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _activeFilter = MutableStateFlow(RecordingFilter.ALL)
    val activeFilter: StateFlow<RecordingFilter> = _activeFilter.asStateFlow()

    private val _readiness = MutableStateFlow(PermissionUtils.checkStatus(application))
    val readiness: StateFlow<AppReadinessStatus> = _readiness.asStateFlow()

    val filteredRecordings: StateFlow<List<RecordingItem>> = combine(
        db.recordings,
        _searchQuery,
        _activeFilter
    ) { items, query, filter ->
        val normalizedQuery = query.trim().lowercase()
        items.filter { item ->
            val matchesFilter = when (filter) {
                RecordingFilter.ALL -> true
                RecordingFilter.INCOMING -> item.callType == CallType.INCOMING
                RecordingFilter.OUTGOING -> item.callType == CallType.OUTGOING
                RecordingFilter.MANUAL -> item.callType == CallType.MANUAL
                RecordingFilter.FAVORITES -> item.isFavorite
            }
            val matchesQuery = normalizedQuery.isEmpty() ||
                item.displayName.lowercase().contains(normalizedQuery) ||
                item.phoneNumber.lowercase().contains(normalizedQuery) ||
                item.notes.lowercase().contains(normalizedQuery)
            matchesFilter && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun refreshReadiness() {
        _readiness.value = PermissionUtils.checkStatus(getApplication())
        db.refresh()
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectFilter(filter: RecordingFilter) {
        _activeFilter.value = filter
    }

    fun toggleManualRecording() {
        if (liveRecordingState.value.isRecording) {
            CallRecordingService.stopRecording(getApplication())
        } else {
            audioPlayer.pause()
            CallRecordingService.startRecording(getApplication(), CallType.MANUAL)
        }
    }

    fun stopActiveRecording() {
        CallRecordingService.stopRecording(getApplication())
    }

    fun clearRecordingError() {
        RecordingStateHolder.clearError()
    }

    fun toggleFavorite(item: RecordingItem) {
        db.toggleFavorite(item.id, !item.isFavorite)
    }

    fun updateDetails(item: RecordingItem, newDisplayName: String, newNotes: String) {
        val safeName = newDisplayName.trim().ifBlank { item.displayName }
        db.updateDisplayNameAndNotes(item.id, safeName, newNotes)
    }

    fun deleteRecording(item: RecordingItem) {
        if (playbackState.value.activeItem?.id == item.id) {
            audioPlayer.stop()
        }
        db.delete(item)
    }

    fun shareRecording(context: Context, item: RecordingItem) {
        val file = File(item.filePath)
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "audio/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, item.displayName)
            putExtra(Intent.EXTRA_TEXT, com.callrecorder.app.util.Formatters.buildShareSummary(item))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "مشاركة التسجيل الصوتي"))
    }

    // Settings mutations
    fun setAutoRecordEnabled(enabled: Boolean) = settingsStore.setAutoRecordEnabled(enabled)
    fun setAudioSource(option: AudioSourceOption) = settingsStore.setAudioSource(option)
    fun setAudioQuality(option: AudioQualityOption) = settingsStore.setAudioQuality(option)
    fun setAutoSpeakerphone(enabled: Boolean) = settingsStore.setAutoSpeakerphone(enabled)
    fun setRetention(option: RetentionOption) {
        settingsStore.setRetention(option)
        option.days?.let { db.purgeOlderThanDays(it) }
    }

    override fun onCleared() {
        audioPlayer.release()
        super.onCleared()
    }
}
