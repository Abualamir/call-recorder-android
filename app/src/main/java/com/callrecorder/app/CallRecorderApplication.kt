package com.callrecorder.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.callrecorder.app.data.RecordingsDatabase
import com.callrecorder.app.data.SettingsStore

class CallRecorderApplication : Application() {

    lateinit var settingsStore: SettingsStore
        private set

    lateinit var recordingsDatabase: RecordingsDatabase
        private set

    override fun onCreate() {
        super.onCreate()
        settingsStore = SettingsStore(this)
        recordingsDatabase = RecordingsDatabase(this)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                RECORDING_CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
                enableLights(false)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    companion object {
        const val RECORDING_CHANNEL_ID = "call_recording_active_channel"
    }
}
