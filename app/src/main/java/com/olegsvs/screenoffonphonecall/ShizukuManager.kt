package com.olegsvs.screenoffonphonecall

import android.content.ComponentName
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.util.Log
import com.olegsvs.screenoffonphonecall.service.ScreenOffUserService
import rikka.shizuku.Shizuku
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Manages Shizuku connection and UserService binding
 */
class ShizukuManager private constructor() {

    companion object {
        private const val TAG = "ShizukuManager"
        
        @Volatile
        private var instance: ShizukuManager? = null

        fun getInstance(): ShizukuManager {
            return instance ?: synchronized(this) {
                instance ?: ShizukuManager().also { instance = it }
            }
        }
    }

    interface ShizukuStateListener {
        fun onShizukuAvailable()
        fun onShizukuUnavailable()
        fun onPermissionGranted()
        fun onPermissionDenied()
        fun onServiceConnected()
        fun onServiceDisconnected()
    }

    private val listeners = CopyOnWriteArrayList<ShizukuStateListener>()
    private var screenOffService: IScreenOffService? = null
    private var isBinderAlive = false
    private var isServiceBound = false

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        Log.i(TAG, "Binder received")
        isBinderAlive = true
        listeners.forEach { it.onShizukuAvailable() }
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        Log.i(TAG, "Binder dead")
        isBinderAlive = false
        screenOffService = null
        isServiceBound = false
        listeners.forEach { it.onShizukuUnavailable() }
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        Log.i(TAG, "Permission result: requestCode=$requestCode, grantResult=$grantResult")
        if (grantResult == PackageManager.PERMISSION_GRANTED) {
            listeners.forEach { it.onPermissionGranted() }
        } else {
            listeners.forEach { it.onPermissionDenied() }
        }
    }

    private val userServiceArgs = Shizuku.UserServiceArgs(
        ComponentName(BuildConfig.APPLICATION_ID, ScreenOffUserService::class.java.name)
    )
        .daemon(false)
        .processNameSuffix("screen_off_service")
        .debuggable(BuildConfig.DEBUG)
        .version(BuildConfig.VERSION_CODE)

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            Log.i(TAG, "UserService connected: $name")
            if (binder != null && binder.pingBinder()) {
                screenOffService = IScreenOffService.Stub.asInterface(binder)
                isServiceBound = true
                listeners.forEach { it.onServiceConnected() }
                
                // Execute pending actions
                pendingActions.forEach { action ->
                    screenOffService?.let { service ->
                        try {
                            action(service)
                        } catch (e: Exception) {
                            Log.e(TAG, "Error executing pending action", e)
                        }
                    }
                }
                pendingActions.clear()
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            Log.i(TAG, "UserService disconnected: $name")
            screenOffService = null
            isServiceBound = false
            listeners.forEach { it.onServiceDisconnected() }
        }
    }

    private val pendingActions = CopyOnWriteArrayList<(IScreenOffService) -> Unit>()

    fun init() {
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)
    }

    fun destroy() {
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        Shizuku.removeRequestPermissionResultListener(permissionResultListener)
    }

    fun addListener(listener: ShizukuStateListener) {
        listeners.add(listener)
    }

    fun removeListener(listener: ShizukuStateListener) {
        listeners.remove(listener)
    }

    fun isShizukuAvailable(): Boolean {
        return try {
            isBinderAlive && !Shizuku.isPreV11()
        } catch (e: Exception) {
            false
        }
    }

    fun hasPermission(): Boolean {
        return try {
            isShizukuAvailable() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (e: Exception) {
            false
        }
    }

    fun requestPermission(requestCode: Int) {
        if (!isShizukuAvailable()) {
            Log.e(TAG, "Shizuku not available")
            return
        }
        
        if (Shizuku.shouldShowRequestPermissionRationale()) {
            Log.w(TAG, "User denied permission permanently")
            listeners.forEach { it.onPermissionDenied() }
            return
        }
        
        Shizuku.requestPermission(requestCode)
    }

    fun bindService() {
        if (!hasPermission()) {
            Log.e(TAG, "No Shizuku permission")
            return
        }

        try {
            if (Shizuku.getVersion() < 10) {
                Log.e(TAG, "Shizuku version too old")
                return
            }
            Shizuku.bindUserService(userServiceArgs, serviceConnection)
            Log.i(TAG, "Binding UserService...")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to bind UserService", e)
        }
    }

    fun unbindService() {
        try {
            if (isServiceBound) {
                Shizuku.unbindUserService(userServiceArgs, serviceConnection, true)
                Log.i(TAG, "UserService unbound")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to unbind UserService", e)
        }
        screenOffService = null
        isServiceBound = false
    }

    fun isServiceConnected(): Boolean = isServiceBound && screenOffService != null

    fun getService(): IScreenOffService? = screenOffService

    /**
     * Execute action with service, or queue it if not yet connected
     */
    fun executeWithService(action: (IScreenOffService) -> Unit) {
        val service = screenOffService
        if (service != null) {
            try {
                action(service)
            } catch (e: Exception) {
                Log.e(TAG, "Error executing action", e)
            }
        } else {
            Log.w(TAG, "Service not connected, queueing action")
            pendingActions.add(action)
            
            // Try to bind if we have permission
            if (hasPermission() && !isServiceBound) {
                bindService()
            }
        }
    }

    fun getShizukuUid(): Int {
        return try {
            Shizuku.getUid()
        } catch (e: Exception) {
            -1
        }
    }

    fun getShizukuVersion(): Int {
        return try {
            Shizuku.getVersion()
        } catch (e: Exception) {
            -1
        }
    }
}
