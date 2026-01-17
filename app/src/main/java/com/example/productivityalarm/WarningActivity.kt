package com.example.productivityalarm

import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity

class WarningActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_warning)

        val dismissButton: Button = findViewById(R.id.dismiss_button)
        dismissButton.setOnClickListener {
            finish() // Close the warning screen
        }
    }
}