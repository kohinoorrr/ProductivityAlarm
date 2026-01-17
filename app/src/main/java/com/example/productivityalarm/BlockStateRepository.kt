package com.example.productivityalarm

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

// This object holds the app's real-time blocking state.
object BlockStateRepository {
    private val _blockedApps = MutableStateFlow<Set<String>>(emptySet())
    val blockedAppsFlow = _blockedApps.asStateFlow()

    fun addBlockedApp(packageName: String) {
        _blockedApps.value = _blockedApps.value + packageName
    }

    fun removeBlockedApp(packageName: String) {
        _blockedApps.value = _blockedApps.value - packageName
    }
}