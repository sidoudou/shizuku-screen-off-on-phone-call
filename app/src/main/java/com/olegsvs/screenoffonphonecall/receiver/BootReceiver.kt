package com.olegsvs.screenoffonphonecall.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.olegsvs.screenoffonphonecall.ShizukuManager
import com.olegsvs.screenoffonphonecall.service.CallStateService

/**
 * Receiver to restart call monitoring service after device boot
 */
class BootReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "BootReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Log.i(TAG, "Boot completed")

            val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
            val wasEnabled = prefs.getBoolean("call_service_enabled", false)

            if (wasEnabled) {
                Log.i(TAG, "Restarting call monitoring service")
                
                // Initialize Shizuku manager
                ShizukuManager.getInstance().init()
                
                // Bind Shizuku service if available
                if (ShizukuManager.getInstance().hasPermission()) {
                    ShizukuManager.getInstance().bindService()
                }
                
                // Start call state service
                CallStateService.start(context)
            }
        }
    }
}
