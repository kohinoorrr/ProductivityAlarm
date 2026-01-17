package com.example.productivityalarm

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_classifications")
data class AppClassification(
    @PrimaryKey val packageName: String,
    var isDistracting: Boolean,

    // Layer 1 Settings (Default: 1 hour)
    var dailyLimitMillis: Long = 3600000L,

    // Layer 2 Settings (Default: 30 seconds)
    var layer2BlockMillis: Long = 30000L,

    // Layer 3 Settings
    var layer3ThresholdMultiplier: Float = 1.5f, // Default: Trigger at 1.5x daily limit
    var layer3BlockMillis: Long = 300000L,     // Default: 5 minutes (300,000 ms)

    // State Tracking Flags
    var layer1NotifiedToday: Boolean = false,
    var layer2BlockedToday: Boolean = false,
    var layer3BlockedToday: Boolean = false
)