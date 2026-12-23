package com.callrecorder.app.service

import com.callrecorder.app.data.LiveRecordingState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object RecordingStateHolder {
    private val _state = MutableStateFlow(LiveRecordingState())
    val state: StateFlow<LiveRecordingState> = _state.asStateFlow()

    fun update(transform: (LiveRecordingState) -> LiveRecordingState) {
        _state.value = transform(_state.value)
    }

    fun clearError() {
        _state.value = _state.value.copy(lastError = null)
    }
}
