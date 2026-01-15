package com.olegsvs.screenoffonphonecall

import android.app.Application
import android.os.Build
import android.util.Log
import org.lsposed.hiddenapibypass.HiddenApiBypass
import rikka.sui.Sui

class App : Application() {

    companion object {
        private const val TAG = "ScreenOffApp"
    }

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "Application created")

        // Bypass hidden API restrictions on Android 9+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            HiddenApiBypass.addHiddenApiExemptions("")
        }

        // Initialize Sui (for Magisk users)
        Sui.init(packageName)
    }
}
