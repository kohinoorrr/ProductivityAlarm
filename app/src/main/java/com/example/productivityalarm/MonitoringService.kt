package com.example.productivityalarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

class MonitoringService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var loggingRunnable: Runnable
    private val LOGGING_INTERVAL = 2000L // 2 seconds

    private lateinit var db: AppDatabase
    private var lastCheckedDay = -1 // To track the day for resetting flags

    override fun onCreate() {
        super.onCreate()
        db = AppDatabase.getDatabase(this)
        Log.d("MonitoringService", "Service Created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d("MonitoringService", "Service Starting")
        createNotificationChannel()
        val notification = NotificationCompat.Builder(this, "monitoring_channel")
            .setContentTitle("Productivity Alarm")
            .setContentText("Monitoring app usage...")
            .setSmallIcon(R.mipmap.ic_launcher)
            .build()

        startForeground(1, notification)

        loggingRunnable = Runnable {
            val foregroundApp = getForegroundApp()
            Log.d("ServiceCheck", "Detected App: $foregroundApp")

            if (foregroundApp != null) {
                CoroutineScope(Dispatchers.IO).launch {
                    val event = UsageEvent(packageName = foregroundApp, timestamp = System.currentTimeMillis())
                    db.usageEventDao().insert(event)

                    checkAndResetDailyFlags()

                    applyEnforcementLogic(foregroundApp)
                }
            }
            handler.postDelayed(loggingRunnable, LOGGING_INTERVAL)
        }

        handler.post(loggingRunnable)
        Log.d("MonitoringService", "Logging Runnable Posted")

        return START_STICKY
    }

    private suspend fun checkAndResetDailyFlags() {
        val today = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        if (today != lastCheckedDay) {
            Log.d("Enforcement", "It's a new day! Resetting all notification flags.")
            db.appClassificationDao().resetAllNotificationFlags()
            lastCheckedDay = today
        }
    }

    private suspend fun applyEnforcementLogic(currentAppPackage: String) {
        val appSettings = db.appClassificationDao().getClassificationForApp(currentAppPackage)

        if (appSettings == null || !appSettings.isDistracting) {
            return
        }

        Log.d("Enforcement", "Checking distracting app: $currentAppPackage")

        val startOfDay = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
        }.timeInMillis

        val eventCount = db.usageEventDao().getEventCountForPackagesSince(listOf(currentAppPackage), startOfDay)
        val totalUsageMs = eventCount * LOGGING_INTERVAL

        Log.d("Enforcement", "Usage for $currentAppPackage: $totalUsageMs ms. Limit: ${appSettings.dailyLimitMillis} ms.")

        val layer3ThresholdMs = (appSettings.dailyLimitMillis * appSettings.layer3ThresholdMultiplier).toLong()

        // Layer 3: Extended Block
        if (totalUsageMs > layer3ThresholdMs && !appSettings.layer3BlockedToday) {
            Log.d("Enforcement", "LAYER 3 TRIGGERED for $currentAppPackage.")
            appSettings.layer3BlockedToday = true
            db.appClassificationDao().upsert(appSettings)
            handler.post { showBlockingScreen(appSettings.layer3BlockMillis) }
        }

        // Layer 2: Temporary Block
        else if (totalUsageMs > appSettings.dailyLimitMillis && appSettings.layer1NotifiedToday && !appSettings.layer2BlockedToday) {
            Log.d("Enforcement", "LAYER 2 TRIGGERED for $currentAppPackage.")
            appSettings.layer2BlockedToday = true
            db.appClassificationDao().upsert(appSettings)
            handler.post { showBlockingScreen(appSettings.layer2BlockMillis) }
        }

        // Layer 1: Initial Warning
        else if (totalUsageMs > appSettings.dailyLimitMillis && !appSettings.layer1NotifiedToday) {
            Log.d("Enforcement", "LAYER 1 TRIGGERED for $currentAppPackage.")
            appSettings.layer1NotifiedToday = true
            db.appClassificationDao().upsert(appSettings)
            handler.post { showWarningScreen() }
        }
    }

    private fun showWarningScreen() {
        Log.d("Enforcement", "Attempting to show Warning Screen")
        val intent = Intent(this, WarningActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        try { startActivity(intent) } catch (e: Exception) { Log.e("Enforcement", "Error starting WarningActivity", e) }
    }

    private fun showBlockingScreen(durationMillis: Long) {
        Log.d("Enforcement", "Attempting to show Blocking Screen for $durationMillis ms")
        val intent = Intent(this, BlockerActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(BlockerActivity.EXTRA_BLOCK_DURATION, durationMillis)
        }
        try { startActivity(intent) } catch (e: Exception) { Log.e("Enforcement", "Error starting BlockerActivity", e) }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::loggingRunnable.isInitialized) {
            handler.removeCallbacks(loggingRunnable)
        }
        Log.d("MonitoringService", "Service Destroyed")
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        val channelId = "monitoring_channel"
        val name = "Monitoring Service"
        val descriptionText = "Channel for the app usage monitoring service"
        val importance = NotificationManager.IMPORTANCE_LOW
        val channel = NotificationChannel(channelId, name, importance).apply {
            description = descriptionText
        }
        val notificationManager: NotificationManager =
            getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }

    private fun getForegroundApp(): String? {
        var currentApp: String? = null
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager?
        if (usm == null) {
            Log.e("MonitoringService", "UsageStatsManager not available.")
            return null
        }
        val time = System.currentTimeMillis()
        val appList = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, time - 10000, time)
        if (appList != null && appList.isNotEmpty()) {
            var latestUsageStats: android.app.usage.UsageStats? = null
            for (usageStats in appList) {
                if (latestUsageStats == null || usageStats.lastTimeUsed > latestUsageStats.lastTimeUsed) {
                    latestUsageStats = usageStats
                }
            }
            currentApp = latestUsageStats?.packageName
        }
        return currentApp
    }
}