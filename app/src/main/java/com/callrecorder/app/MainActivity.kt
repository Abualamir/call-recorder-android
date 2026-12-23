package com.callrecorder.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.callrecorder.app.service.CallRecorderAccessibilityService
import com.callrecorder.app.ui.MainViewModel
import com.callrecorder.app.ui.screens.RecordingsScreen
import com.callrecorder.app.ui.screens.SettingsScreen
import com.callrecorder.app.ui.theme.CallRecorderTheme
import com.callrecorder.app.util.PermissionUtils

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        CallRecorderAccessibilityService.ensureTelephonyRegistered()
        viewModel.refreshReadiness()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            CallRecorderTheme {
                var showSettings by rememberSaveable { mutableStateOf(false) }

                val recordings by viewModel.filteredRecordings.collectAsState()
                val allRecordings by viewModel.allRecordings.collectAsState()
                val searchQuery by viewModel.searchQuery.collectAsState()
                val activeFilter by viewModel.activeFilter.collectAsState()
                val liveState by viewModel.liveRecordingState.collectAsState()
                val playbackState by viewModel.playbackState.collectAsState()
                val settings by viewModel.settings.collectAsState()
                val readiness by viewModel.readiness.collectAsState()

                if (showSettings) {
                    SettingsScreen(
                        settings = settings,
                        readiness = readiness,
                        allRecordings = allRecordings,
                        onBack = { showSettings = false },
                        onAutoRecordChange = viewModel::setAutoRecordEnabled,
                        onAudioSourceChange = viewModel::setAudioSource,
                        onAudioQualityChange = viewModel::setAudioQuality,
                        onAutoSpeakerphoneChange = viewModel::setAutoSpeakerphone,
                        onRetentionChange = viewModel::setRetention,
                        onRequestPermissions = { requestAllPermissions() },
                        onOpenAccessibility = { PermissionUtils.openAccessibilitySettings(this) },
                        onOpenBatteryOptimization = { PermissionUtils.openBatteryOptimizationSettings(this) },
                        onOpenAppSettings = { PermissionUtils.openAppSettings(this) }
                    )
                } else {
                    RecordingsScreen(
                        recordings = recordings,
                        searchQuery = searchQuery,
                        activeFilter = activeFilter,
                        liveState = liveState,
                        playbackState = playbackState,
                        settings = settings,
                        readiness = readiness,
                        onSearchChange = viewModel::updateSearchQuery,
                        onFilterSelect = viewModel::selectFilter,
                        onToggleManualRecording = {
                            if (!readiness.hasRecordAudio) {
                                requestAllPermissions()
                            } else {
                                viewModel.toggleManualRecording()
                            }
                        },
                        onStopActiveRecording = viewModel::stopActiveRecording,
                        onClearError = viewModel::clearRecordingError,
                        onPlayItem = { viewModel.audioPlayer.playOrToggle(it) },
                        onSeekTo = { viewModel.audioPlayer.seekTo(it) },
                        onRewind10 = { viewModel.audioPlayer.seekBy(-10_000L) },
                        onForward10 = { viewModel.audioPlayer.seekBy(10_000L) },
                        onCycleSpeed = { viewModel.audioPlayer.cycleSpeed() },
                        onClosePlayer = { viewModel.audioPlayer.stop() },
                        onToggleFavorite = viewModel::toggleFavorite,
                        onUpdateDetails = viewModel::updateDetails,
                        onShareItem = { viewModel.shareRecording(this, it) },
                        onDeleteItem = viewModel::deleteRecording,
                        onRequestPermissions = { requestAllPermissions() },
                        onOpenAccessibility = { PermissionUtils.openAccessibilitySettings(this) },
                        onOpenBatteryOptimization = { PermissionUtils.openBatteryOptimizationSettings(this) },
                        onOpenSettings = { showSettings = true }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        CallRecorderAccessibilityService.ensureTelephonyRegistered()
        viewModel.refreshReadiness()
    }

    private fun requestAllPermissions() {
        permissionLauncher.launch(PermissionUtils.requiredRuntimePermissions())
    }
}
