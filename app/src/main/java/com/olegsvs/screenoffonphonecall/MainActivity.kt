package com.olegsvs.screenoffonphonecall

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.olegsvs.screenoffonphonecall.databinding.ActivityMainBinding
import com.olegsvs.screenoffonphonecall.service.CallStateService

class MainActivity : AppCompatActivity(), ShizukuManager.ShizukuStateListener {

    companion object {
        private const val TAG = "MainActivity"
        private const val SHIZUKU_PERMISSION_REQUEST_CODE = 1001
    }

    private lateinit var binding: ActivityMainBinding
    private val shizukuManager = ShizukuManager.getInstance()
    private val prefs by lazy { getSharedPreferences("app_prefs", MODE_PRIVATE) }

    private val phonePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.all { it.value }
        if (allGranted) {
            Log.i(TAG, "Phone permissions granted")
            updateUI()
        } else {
            Log.w(TAG, "Phone permissions denied")
            Toast.makeText(this, R.string.phone_permission_required, Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        shizukuManager.init()
        shizukuManager.addListener(this)

        setupClickListeners()
        updateUI()
    }

    override fun onDestroy() {
        super.onDestroy()
        shizukuManager.removeListener(this)
    }

    private fun setupClickListeners() {
        binding.btnRequestShizukuPermission.setOnClickListener {
            if (shizukuManager.isShizukuAvailable()) {
                shizukuManager.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
            } else {
                openShizukuApp()
            }
        }

        binding.btnRequestPhonePermission.setOnClickListener {
            requestPhonePermissions()
        }

        binding.btnBindService.setOnClickListener {
            shizukuManager.bindService()
        }

        binding.btnToggleService.setOnClickListener {
            toggleCallStateService()
        }

        binding.btnTestScreenOff.setOnClickListener {
            testScreenOff()
        }

        binding.btnOpenShizuku.setOnClickListener {
            openShizukuApp()
        }
    }

    private fun updateUI() {
        val isShizukuAvailable = shizukuManager.isShizukuAvailable()
        val hasShizukuPermission = shizukuManager.hasPermission()
        val hasPhonePermission = hasPhonePermissions()
        val isServiceConnected = shizukuManager.isServiceConnected()
        val isCallServiceRunning = isCallStateServiceEnabled()

        // Shizuku status
        binding.statusShizuku.text = when {
            !isShizukuAvailable -> getString(R.string.status_shizuku_not_available)
            !hasShizukuPermission -> getString(R.string.status_shizuku_no_permission)
            else -> {
                val uid = shizukuManager.getShizukuUid()
                val mode = if (uid == 0) "root" else "adb (shell)"
                getString(R.string.status_shizuku_ok, mode, shizukuManager.getShizukuVersion())
            }
        }
        binding.statusShizuku.setTextColor(
            ContextCompat.getColor(this, 
                if (hasShizukuPermission) R.color.status_ok else R.color.status_error)
        )

        // Phone permission status
        binding.statusPhonePermission.text = if (hasPhonePermission) {
            getString(R.string.status_permission_granted)
        } else {
            getString(R.string.status_permission_required)
        }
        binding.statusPhonePermission.setTextColor(
            ContextCompat.getColor(this, 
                if (hasPhonePermission) R.color.status_ok else R.color.status_error)
        )

        // Service status
        binding.statusService.text = if (isServiceConnected) {
            try {
                shizukuManager.getService()?.serviceInfo ?: getString(R.string.status_service_connected)
            } catch (e: Exception) {
                getString(R.string.status_service_connected)
            }
        } else {
            getString(R.string.status_service_not_connected)
        }
        binding.statusService.setTextColor(
            ContextCompat.getColor(this, 
                if (isServiceConnected) R.color.status_ok else R.color.status_error)
        )

        // Call monitoring status
        binding.statusCallMonitoring.text = if (isCallServiceRunning) {
            getString(R.string.status_monitoring_active)
        } else {
            getString(R.string.status_monitoring_inactive)
        }
        binding.statusCallMonitoring.setTextColor(
            ContextCompat.getColor(this, 
                if (isCallServiceRunning) R.color.status_ok else R.color.status_warning)
        )

        // Button states
        binding.btnRequestShizukuPermission.visibility = 
            if (!hasShizukuPermission) View.VISIBLE else View.GONE
        binding.btnRequestShizukuPermission.text = 
            if (!isShizukuAvailable) getString(R.string.btn_open_shizuku) 
            else getString(R.string.btn_request_shizuku_permission)

        binding.btnRequestPhonePermission.visibility = 
            if (!hasPhonePermission) View.VISIBLE else View.GONE

        binding.btnBindService.visibility = 
            if (hasShizukuPermission && !isServiceConnected) View.VISIBLE else View.GONE

        binding.btnToggleService.isEnabled = hasShizukuPermission && hasPhonePermission
        binding.btnToggleService.text = if (isCallServiceRunning) {
            getString(R.string.btn_stop_monitoring)
        } else {
            getString(R.string.btn_start_monitoring)
        }

        binding.btnTestScreenOff.isEnabled = isServiceConnected
    }

    private fun hasPhonePermissions(): Boolean {
        val readPhoneState = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE)
        return readPhoneState == PackageManager.PERMISSION_GRANTED
    }

    private fun requestPhonePermissions() {
        val permissions = mutableListOf(Manifest.permission.READ_PHONE_STATE)
        
        // Android 13+ requires POST_NOTIFICATIONS for foreground service
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        
        phonePermissionLauncher.launch(permissions.toTypedArray())
    }

    private fun toggleCallStateService() {
        if (isCallStateServiceEnabled()) {
            stopCallStateService()
        } else {
            startCallStateService()
        }
        updateUI()
    }

    private fun isCallStateServiceEnabled(): Boolean {
        return prefs.getBoolean("call_service_enabled", false)
    }

    private fun startCallStateService() {
        if (!shizukuManager.hasPermission()) {
            Toast.makeText(this, R.string.shizuku_permission_required, Toast.LENGTH_SHORT).show()
            return
        }
        if (!hasPhonePermissions()) {
            Toast.makeText(this, R.string.phone_permission_required, Toast.LENGTH_SHORT).show()
            return
        }
        
        // Ensure Shizuku UserService is connected
        if (!shizukuManager.isServiceConnected()) {
            shizukuManager.bindService()
        }
        
        CallStateService.start(this)
        prefs.edit().putBoolean("call_service_enabled", true).apply()
        Toast.makeText(this, R.string.monitoring_started, Toast.LENGTH_SHORT).show()
    }

    private fun stopCallStateService() {
        CallStateService.stop(this)
        prefs.edit().putBoolean("call_service_enabled", false).apply()
        Toast.makeText(this, R.string.monitoring_stopped, Toast.LENGTH_SHORT).show()
    }

    private fun testScreenOff() {
        shizukuManager.executeWithService { service ->
            try {
                Toast.makeText(this, R.string.turning_screen_off, Toast.LENGTH_SHORT).show()
                Thread.sleep(1000) // Give time to read the toast
                service.turnScreenOff()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to turn screen off", e)
                runOnUiThread {
                    Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun openShizukuApp() {
        try {
            val intent = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
            if (intent != null) {
                startActivity(intent)
            } else {
                // Shizuku not installed, open Play Store
                val playStoreIntent = Intent(Intent.ACTION_VIEW, 
                    Uri.parse("https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api"))
                startActivity(playStoreIntent)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to open Shizuku", e)
        }
    }

    // ShizukuStateListener implementation
    override fun onShizukuAvailable() {
        runOnUiThread { updateUI() }
    }

    override fun onShizukuUnavailable() {
        runOnUiThread { updateUI() }
    }

    override fun onPermissionGranted() {
        runOnUiThread {
            Toast.makeText(this, R.string.shizuku_permission_granted, Toast.LENGTH_SHORT).show()
            updateUI()
            shizukuManager.bindService()
        }
    }

    override fun onPermissionDenied() {
        runOnUiThread {
            Toast.makeText(this, R.string.shizuku_permission_denied, Toast.LENGTH_LONG).show()
            updateUI()
        }
    }

    override fun onServiceConnected() {
        runOnUiThread {
            Toast.makeText(this, R.string.service_connected, Toast.LENGTH_SHORT).show()
            updateUI()
        }
    }

    override fun onServiceDisconnected() {
        runOnUiThread {
            updateUI()
        }
    }
}
