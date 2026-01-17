package com.example.productivityalarm

import android.os.Bundle
import android.os.CountDownTimer
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.util.concurrent.TimeUnit

class BlockerActivity : AppCompatActivity() {

    private lateinit var countdownTimerText: TextView
    private var timer: CountDownTimer? = null
    private var blockDurationMillis: Long = 30000
    private var blockedPackageName: String? = null

    companion object {
        const val EXTRA_BLOCK_DURATION = "EXTRA_BLOCK_DURATION"
        const val EXTRA_PACKAGE_NAME = "EXTRA_PACKAGE_NAME" // Key for the app name
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_blocker)

        // Read the duration and package name from the Intent
        blockDurationMillis = intent.getLongExtra(EXTRA_BLOCK_DURATION, 30000L)
        blockedPackageName = intent.getStringExtra(EXTRA_PACKAGE_NAME)

        countdownTimerText = findViewById(R.id.countdown_timer)
        startCountdown()
    }

    private fun startCountdown() {
        timer?.cancel()
        timer = object : CountDownTimer(blockDurationMillis, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                countdownTimerText.text = "Blocking ends in: ${formatDuration(millisUntilFinished)}"
            }

            override fun onFinish() {
                // Timer finished, remove app from blocked state
                blockedPackageName?.let { BlockStateRepository.removeBlockedApp(it) }
                finish() // Close the blocking screen
            }
        }.start()
    }

    private fun formatDuration(millis: Long): String {
        val minutes = TimeUnit.MILLISECONDS.toMinutes(millis)
        val seconds = TimeUnit.MILLISECONDS.toSeconds(millis) % 60
        return if (minutes > 0) {
            String.format("%d min %d sec", minutes, seconds)
        } else {
            String.format("%d sec", seconds)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        timer?.cancel()
        // If activity is destroyed early (e.g., user restarts phone), remove the block
        blockedPackageName?.let { BlockStateRepository.removeBlockedApp(it) }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // Do nothing - user must wait
    }
}