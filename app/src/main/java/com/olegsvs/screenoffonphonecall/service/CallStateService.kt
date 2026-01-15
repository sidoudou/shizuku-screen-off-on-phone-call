package com.olegsvs.screenoffonphonecall.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.olegsvs.screenoffonphonecall.MainActivity
import com.olegsvs.screenoffonphonecall.R
import com.olegsvs.screenoffonphonecall.ShizukuManager

/**
 * Foreground service that monitors phone call state
 * and turns off screen when call is active (off-hook)
 */
class CallStateService : Service() {

    companion object {
        private const val TAG = "CallStateService"
        private const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID = "call_state_service"

        fun start(context: Context) {
            val intent = Intent(context, CallStateService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, CallStateService::class.java)
            context.stopService(intent)
        }
    }

    private var telephonyManager: TelephonyManager? = null
    private var phoneStateListener: PhoneStateListener? = null
    private var telephonyCallback: TelephonyCallback? = null
    private var wasScreenOnBeforeCall = true
    private var isInCall = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "Service created")
        
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, createNotification())
        
        setupPhoneStateListener()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.i(TAG, "Service started")
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.i(TAG, "Service destroyed")
        removePhoneStateListener()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_description)
            setShowBadge(false)
        }
        
        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.createNotificationChannel(channel)
    }

    private fun createNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setSmallIcon(R.drawable.ic_phone)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun setupPhoneStateListener() {
        telephonyManager = getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) 
            != PackageManager.PERMISSION_GRANTED) {
            Log.e(TAG, "READ_PHONE_STATE permission not granted")
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            setupTelephonyCallback()
        } else {
            setupLegacyPhoneStateListener()
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun setupTelephonyCallback() {
        telephonyCallback = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
            override fun onCallStateChanged(state: Int) {
                handleCallStateChanged(state)
            }
        }

        try {
            telephonyManager?.registerTelephonyCallback(
                mainExecutor,
                telephonyCallback!!
            )
            Log.i(TAG, "TelephonyCallback registered")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register TelephonyCallback", e)
        }
    }

    @Suppress("DEPRECATION")
    private fun setupLegacyPhoneStateListener() {
        phoneStateListener = object : PhoneStateListener() {
            @Deprecated("Deprecated in API 31")
            override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                handleCallStateChanged(state)
            }
        }

        try {
            telephonyManager?.listen(phoneStateListener, PhoneStateListener.LISTEN_CALL_STATE)
            Log.i(TAG, "PhoneStateListener registered")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register PhoneStateListener", e)
        }
    }

    private fun handleCallStateChanged(state: Int) {
        Log.i(TAG, "Call state changed: $state (${getStateName(state)})")

        when (state) {
            TelephonyManager.CALL_STATE_OFFHOOK -> {
                // Call is active (answered)
                if (!isInCall) {
                    isInCall = true
                    onCallStarted()
                }
            }
            TelephonyManager.CALL_STATE_IDLE -> {
                // No active call
                if (isInCall) {
                    isInCall = false
                    onCallEnded()
                }
            }
            TelephonyManager.CALL_STATE_RINGING -> {
                // Incoming call ringing - don't turn off screen yet
                Log.i(TAG, "Phone is ringing")
            }
        }
    }

    private fun onCallStarted() {
        Log.i(TAG, "Call started - turning screen off")
        
        ShizukuManager.getInstance().executeWithService { service ->
            try {
                wasScreenOnBeforeCall = service.isScreenOn
                service.turnScreenOff()
                Log.i(TAG, "Screen turned off via Shizuku service")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to turn screen off", e)
            }
        }
    }

    private fun onCallEnded() {
        Log.i(TAG, "Call ended")
        
        // Optionally turn screen back on
        if (wasScreenOnBeforeCall) {
            ShizukuManager.getInstance().executeWithService { service ->
                try {
                    service.turnScreenOn()
                    Log.i(TAG, "Screen turned on via Shizuku service")
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to turn screen on", e)
                }
            }
        }
    }

    private fun removePhoneStateListener() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            telephonyCallback?.let {
                telephonyManager?.unregisterTelephonyCallback(it)
            }
        } else {
            @Suppress("DEPRECATION")
            telephonyManager?.listen(phoneStateListener, PhoneStateListener.LISTEN_NONE)
        }
    }

    private fun getStateName(state: Int): String = when (state) {
        TelephonyManager.CALL_STATE_IDLE -> "IDLE"
        TelephonyManager.CALL_STATE_RINGING -> "RINGING"
        TelephonyManager.CALL_STATE_OFFHOOK -> "OFFHOOK"
        else -> "UNKNOWN"
    }
}
