package com.callrecorder.app.service

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.view.accessibility.AccessibilityEvent
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Minimal, privacy-preserving AccessibilityService helper.
 * 1) On Android 10+, allows MediaRecorder with AudioSource.VOICE_RECOGNITION
 *    to capture voice streams during active calls silently without alerting the other party.
 * 2) Registers a live TelephonyCallback / PhoneStateListener so automatic call recording
 *    triggers reliably even when OEM battery managers restrict background broadcasts.
 * It deliberately does NOT inspect or read window content.
 */
class CallRecorderAccessibilityService : AccessibilityService() {

    private var telephonyManager: TelephonyManager? = null
    private var telephonyCallback: Any? = null
    @Suppress("DEPRECATION")
    private var legacyPhoneStateListener: PhoneStateListener? = null
    private var isTelephonyRegistered: Boolean = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isRunning.value = true
        registerTelephonyListenerIfPermitted()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally no-op: no screen content is inspected or collected.
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onDestroy() {
        unregisterTelephonyListener()
        if (instance === this) {
            instance = null
        }
        _isRunning.value = false
        super.onDestroy()
    }

    fun registerTelephonyListenerIfPermitted() {
        if (isTelephonyRegistered) return
        val hasPhoneState = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPhoneState) return

        val tm = getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return
        telephonyManager = tm

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                registerModernCallback(tm)
            } else {
                registerLegacyListener(tm)
            }
            isTelephonyRegistered = true
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun registerModernCallback(tm: TelephonyManager) {
        val cb = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
            override fun onCallStateChanged(state: Int) {
                val mapped = mapTelephonyState(state) ?: return
                CallStateCoordinator.onTelephonyStateChanged(
                    context = applicationContext,
                    state = mapped,
                    phoneNumber = null
                )
            }
        }
        tm.registerTelephonyCallback(mainExecutor, cb)
        telephonyCallback = cb
    }

    @Suppress("DEPRECATION")
    private fun registerLegacyListener(tm: TelephonyManager) {
        val listener = object : PhoneStateListener() {
            @Deprecated("Deprecated in Java")
            override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                val mapped = mapTelephonyState(state) ?: return
                CallStateCoordinator.onTelephonyStateChanged(
                    context = applicationContext,
                    state = mapped,
                    phoneNumber = phoneNumber
                )
            }
        }
        tm.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
        legacyPhoneStateListener = listener
    }

    private fun unregisterTelephonyListener() {
        if (!isTelephonyRegistered) return
        val tm = telephonyManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (telephonyCallback as? TelephonyCallback)?.let {
                    tm.unregisterTelephonyCallback(it)
                }
                telephonyCallback = null
            } else {
                @Suppress("DEPRECATION")
                legacyPhoneStateListener?.let {
                    tm.listen(it, PhoneStateListener.LISTEN_NONE)
                }
                legacyPhoneStateListener = null
            }
        }
        isTelephonyRegistered = false
    }

    private fun mapTelephonyState(state: Int): TelephonyState? = when (state) {
        TelephonyManager.CALL_STATE_IDLE -> TelephonyState.IDLE
        TelephonyManager.CALL_STATE_RINGING -> TelephonyState.RINGING
        TelephonyManager.CALL_STATE_OFFHOOK -> TelephonyState.OFFHOOK
        else -> null
    }

    companion object {
        private var instance: CallRecorderAccessibilityService? = null
        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun ensureTelephonyRegistered() {
            instance?.registerTelephonyListenerIfPermitted()
        }
    }
}
