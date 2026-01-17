package com.example.productivityalarm

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.util.Log
import android.view.accessibility.AccessibilityEvent

class UrlAccessibilityService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            val parentNodeInfo = event.source ?: return
            val packageName = event.packageName.toString()

            if (packageName == "com.android.chrome") { // Example for Chrome
                val capturedUrl = captureUrl(parentNodeInfo, "com.android.chrome:id/url_bar")
                if (capturedUrl != null) {
                    Log.d("UrlCapture", "Chrome URL: $capturedUrl")
                    // Here you would save the URL to your database
                }
            }
        }
    }

    private fun captureUrl(nodeInfo: android.view.accessibility.AccessibilityNodeInfo, resourceId: String): String? {
        val nodes = nodeInfo.findAccessibilityNodeInfosByViewId(resourceId)
        if (nodes.isNullOrEmpty()) {
            return null
        }
        val urlNode = nodes[0]
        return urlNode.text?.toString()
    }

    override fun onInterrupt() {
        // Not used
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        val info = AccessibilityServiceInfo()
        info.eventTypes = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        info.packageNames = arrayOf("com.android.chrome") // Only listen to Chrome
        info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
        serviceInfo = info
    }
}