package com.callrecorder.app.player

import android.media.MediaPlayer
import android.media.PlaybackParams
import com.callrecorder.app.data.RecordingItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class PlaybackUiState(
    val activeItem: RecordingItem? = null,
    val isPlaying: Boolean = false,
    val positionMillis: Long = 0L,
    val durationMillis: Long = 0L,
    val speed: Float = 1.0f,
    val errorMessage: String? = null
)

class AudioPlayerController(
    private val scope: CoroutineScope
) {
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    fun playOrToggle(item: RecordingItem) {
        val current = _state.value
        if (current.activeItem?.id == item.id && mediaPlayer != null) {
            if (current.isPlaying) {
                pause()
            } else {
                resume()
            }
            return
        }

        stop()

        val file = File(item.filePath)
        if (!file.exists()) {
            _state.value = PlaybackUiState(
                errorMessage = "الملف الصوتي غير موجود على الجهاز"
            )
            return
        }

        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener {
                    progressJob?.cancel()
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        positionMillis = duration.toLong().coerceAtLeast(0L)
                    )
                }
            }
            mediaPlayer = mp
            applySpeed(mp, _state.value.speed)
            mp.start()

            _state.value = PlaybackUiState(
                activeItem = item,
                isPlaying = true,
                positionMillis = 0L,
                durationMillis = mp.duration.toLong().coerceAtLeast(item.durationMillis),
                speed = _state.value.speed,
                errorMessage = null
            )
            startProgressLoop()
        }.onFailure { err ->
            stop()
            _state.value = PlaybackUiState(
                errorMessage = "تعذر تشغيل التسجيل: ${err.localizedMessage ?: "خطأ غير معروف"}"
            )
        }
    }

    fun pause() {
        val mp = mediaPlayer ?: return
        runCatching {
            if (mp.isPlaying) mp.pause()
        }
        progressJob?.cancel()
        _state.value = _state.value.copy(isPlaying = false)
    }

    fun resume() {
        val mp = mediaPlayer ?: return
        runCatching {
            if (mp.currentPosition >= mp.duration && mp.duration > 0) {
                mp.seekTo(0)
            }
            mp.start()
            _state.value = _state.value.copy(isPlaying = true)
            startProgressLoop()
        }
    }

    fun seekTo(positionMillis: Long) {
        val mp = mediaPlayer ?: return
        val clamped = positionMillis.coerceIn(0L, mp.duration.toLong().coerceAtLeast(0L))
        runCatching { mp.seekTo(clamped.toInt()) }
        _state.value = _state.value.copy(positionMillis = clamped)
    }

    fun seekBy(deltaMillis: Long) {
        val current = _state.value.positionMillis
        seekTo(current + deltaMillis)
    }

    fun cycleSpeed() {
        val next = when (_state.value.speed) {
            1.0f -> 1.25f
            1.25f -> 1.5f
            1.5f -> 2.0f
            else -> 1.0f
        }
        _state.value = _state.value.copy(speed = next)
        mediaPlayer?.let { applySpeed(it, next) }
    }

    fun stop() {
        progressJob?.cancel()
        progressJob = null
        mediaPlayer?.let { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        mediaPlayer = null
        _state.value = PlaybackUiState(speed = _state.value.speed)
    }

    fun release() {
        stop()
    }

    private fun applySpeed(mp: MediaPlayer, speed: Float) {
        runCatching {
            val wasPlaying = mp.isPlaying
            val params: PlaybackParams = mp.playbackParams
            params.speed = speed
            mp.playbackParams = params
            if (!wasPlaying && mp.isPlaying) {
                mp.pause()
            }
        }
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val mp = mediaPlayer ?: break
                val playing = runCatching { mp.isPlaying }.getOrDefault(false)
                if (!playing) break
                val pos = runCatching { mp.currentPosition.toLong() }.getOrDefault(0L)
                val dur = runCatching { mp.duration.toLong() }.getOrDefault(_state.value.durationMillis)
                _state.value = _state.value.copy(
                    positionMillis = pos,
                    durationMillis = dur.coerceAtLeast(1L)
                )
                delay(200L)
            }
        }
    }
}
