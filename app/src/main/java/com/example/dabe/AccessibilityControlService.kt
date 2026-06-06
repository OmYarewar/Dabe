package com.example.dabe

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class AccessibilityControlService : AccessibilityService() {

    companion object {
        var instance: AccessibilityControlService? = null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Here we will implement screen reading and UI interaction
    }

    override fun onInterrupt() {
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    fun performTap(x: Int, y: Int) {
        val path = Path()
        path.moveTo(x.toFloat(), y.toFloat())
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 100))
            .build()
        dispatchGesture(gesture, null, null)
    }

    fun performSwipe(x1: Int, y1: Int, x2: Int, y2: Int) {
        val path = Path()
        path.moveTo(x1.toFloat(), y1.toFloat())
        path.lineTo(x2.toFloat(), y2.toFloat())
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 500))
            .build()
        dispatchGesture(gesture, null, null)
    }

    fun performHome() {
        performGlobalAction(GLOBAL_ACTION_HOME)
    }

    fun performBack() {
        performGlobalAction(GLOBAL_ACTION_BACK)
    }

    fun readScreenText(): String {
        val rootNode = rootInActiveWindow ?: return "Could not access screen content."
        val sb = java.lang.StringBuilder()
        extractText(rootNode, sb)
        return sb.toString()
    }

    private fun extractText(node: AccessibilityNodeInfo?, sb: java.lang.StringBuilder) {
        if (node == null) return

        if (node.text != null && node.text.isNotBlank()) {
            sb.append(node.text).append("\n")
        } else if (node.contentDescription != null && node.contentDescription.isNotBlank()) {
            sb.append(node.contentDescription).append("\n")
        }

        for (i in 0 until node.childCount) {
            extractText(node.getChild(i), sb)
        }
    }
}
