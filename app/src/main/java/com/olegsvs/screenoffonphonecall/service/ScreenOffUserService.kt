package com.olegsvs.screenoffonphonecall.service

import android.content.Context
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import androidx.annotation.Keep
import com.olegsvs.screenoffonphonecall.IScreenOffService
import com.olegsvs.screenoffonphonecall.stub.IPowerManager
import java.lang.reflect.Method

/**
 * UserService that runs with shell/root privileges via Shizuku
 * Used to control screen power state
 */
class ScreenOffUserService() : IScreenOffService.Stub() {

    companion object {
        private const val TAG = "ScreenOffUserService"
        
        // PowerManager.GO_TO_SLEEP_REASON_PHONE_CALL = 10
        private const val GO_TO_SLEEP_REASON_PHONE_CALL = 10
        
        // PowerManager.GO_TO_SLEEP_FLAG_NO_DOZE = 1
        private const val GO_TO_SLEEP_FLAG_NO_DOZE = 1
        
        // PowerManager.WAKE_REASON_APPLICATION = 2
        private const val WAKE_REASON_APPLICATION = 2
    }

    private var powerManager: IPowerManager? = null

    init {
        Log.i(TAG, "ScreenOffUserService created, UID: ${android.os.Process.myUid()}")
        initPowerManager()
    }

    @Keep
    constructor(context: Context) : this() {
        Log.i(TAG, "ScreenOffUserService created with context: $context")
    }

    private fun initPowerManager() {
        try {
            // Get PowerManager service binder using reflection
            val serviceManagerClass = Class.forName("android.os.ServiceManager")
            val getServiceMethod: Method = serviceManagerClass.getMethod("getService", String::class.java)
            val powerBinder = getServiceMethod.invoke(null, Context.POWER_SERVICE) as? IBinder
            
            if (powerBinder != null) {
                powerManager = IPowerManager.Stub.asInterface(powerBinder)
                Log.i(TAG, "PowerManager initialized successfully")
            } else {
                Log.e(TAG, "Failed to get PowerManager binder")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to init PowerManager", e)
        }
    }

    override fun destroy() {
        Log.i(TAG, "destroy() called")
        System.exit(0)
    }

    override fun exit() {
        destroy()
    }

    override fun turnScreenOff() {
        Log.i(TAG, "turnScreenOff() called")
        try {
            powerManager?.goToSleep(
                SystemClock.uptimeMillis(),
                GO_TO_SLEEP_REASON_PHONE_CALL,
                0
            )
            Log.i(TAG, "Screen turned off successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to turn screen off", e)
            // Fallback: try using input command
            try {
                Runtime.getRuntime().exec(arrayOf("input", "keyevent", "26"))
                Log.i(TAG, "Screen turned off via input keyevent")
            } catch (e2: Exception) {
                Log.e(TAG, "Fallback also failed", e2)
            }
        }
    }

    override fun turnScreenOn() {
        Log.i(TAG, "turnScreenOn() called")
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                powerManager?.wakeUp(
                    SystemClock.uptimeMillis(),
                    WAKE_REASON_APPLICATION,
                    "ScreenOffOnPhoneCall:CallEnded",
                    "com.olegsvs.screenoffonphonecall"
                )
            } else {
                // For older Android versions, use input keyevent
                Runtime.getRuntime().exec(arrayOf("input", "keyevent", "26"))
            }
            Log.i(TAG, "Screen turned on successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to turn screen on", e)
            try {
                Runtime.getRuntime().exec(arrayOf("input", "keyevent", "26"))
            } catch (e2: Exception) {
                Log.e(TAG, "Fallback also failed", e2)
            }
        }
    }

    override fun isScreenOn(): Boolean {
        return try {
            powerManager?.isInteractive ?: true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to check screen state", e)
            true
        }
    }

    override fun getServiceInfo(): String {
        return buildString {
            append("ScreenOffUserService\n")
            append("UID: ${android.os.Process.myUid()}\n")
            append("PID: ${android.os.Process.myPid()}\n")
            append("PowerManager: ${if (powerManager != null) "initialized" else "null"}\n")
            append("Android: ${Build.VERSION.SDK_INT}")
        }
    }
}
