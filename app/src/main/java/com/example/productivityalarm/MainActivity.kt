package com.example.productivityalarm

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var btnUsageStats: Button
    private lateinit var btnOverlay: Button
    private lateinit var btnNotification: Button

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            // After user responds, the UI will update in onResume
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        btnUsageStats = findViewById(R.id.btn_usage_stats)
        btnOverlay = findViewById(R.id.btn_overlay)
        btnNotification = findViewById(R.id.btn_notification)

        btnUsageStats.setOnClickListener {
            val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            startActivity(intent)
        }
        btnOverlay.setOnClickListener {
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            startActivity(intent)
        }
        btnNotification.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        updateUI()
    }

    private fun updateUI() {
        // Check Usage Stats
        val usageStatsGranted = isUsageStatsPermissionGranted()
        btnUsageStats.isEnabled = !usageStatsGranted
        btnUsageStats.alpha = if (usageStatsGranted) 0.5f else 1.0f

        // Check Overlay
        val overlayGranted = Settings.canDrawOverlays(this)
        btnOverlay.isEnabled = !overlayGranted
        btnOverlay.alpha = if (overlayGranted) 0.5f else 1.0f

        // Check Notifications
        val notificationGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true // Not needed on older versions
        }
        btnNotification.isEnabled = !notificationGranted
        btnNotification.alpha = if (notificationGranted) 0.5f else 1.0f

        // If all permissions are granted, proceed
        if (usageStatsGranted && overlayGranted && notificationGranted) {
            startMonitoringServiceAndGoToDashboard()
        }
    }

    private fun startMonitoringServiceAndGoToDashboard() {
        val serviceIntent = Intent(this, MonitoringService::class.java)
        startForegroundService(serviceIntent)
        val dashboardIntent = Intent(this, DashboardActivity::class.java)
        startActivity(dashboardIntent)
        finish()
    }

    private fun isUsageStatsPermissionGranted(): Boolean {
        val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }
}