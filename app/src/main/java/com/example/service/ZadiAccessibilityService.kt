package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Explicit, user-enabled AccessibilityService strictly executing direct voice commands.
 * Never passively collects text, passwords, OTP codes, banking screens, or transmits screen content.
 */
class ZadiAccessibilityService : AccessibilityService() {

    private val cancelScrollFlag = AtomicBoolean(false)

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally no passive logging or monitoring of user screens.
    }

    override fun onInterrupt() {
        cancelScrollFlag.set(true)
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        _isConnected.value = false
        if (instance === this) instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        _isConnected.value = false
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun goBackAction(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)

    fun goHomeAction(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)

    fun openRecentsAction(): Boolean = performGlobalAction(GLOBAL_ACTION_RECENTS)

    fun openPowerDialogAction(): Boolean = performGlobalAction(GLOBAL_ACTION_POWER_DIALOG)

    fun lockScreenAction(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        } else {
            false
        }
    }

    fun stopScrolling() {
        cancelScrollFlag.set(true)
    }

    fun scrollDirection(direction: ScrollDirection): Boolean {
        cancelScrollFlag.set(false)
        val root = rootInActiveWindow
        val scrollableNode = if (root != null) findScrollableNode(root) else null
        if (scrollableNode != null) {
            val action = when (direction) {
                ScrollDirection.DOWN, ScrollDirection.RIGHT -> AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                ScrollDirection.UP, ScrollDirection.LEFT -> AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            }
            if (scrollableNode.performAction(action)) return true
        }
        return performSwipeGesture(direction, strong = false)
    }

    fun swipeDirection(direction: ScrollDirection): Boolean {
        cancelScrollFlag.set(false)
        return performSwipeGesture(direction, strong = true)
    }

    private fun performSwipeGesture(direction: ScrollDirection, strong: Boolean): Boolean {
        val metrics = resources.displayMetrics
        val width = metrics.widthPixels.toFloat().coerceAtLeast(360f)
        val height = metrics.heightPixels.toFloat().coerceAtLeast(640f)
        val centerX = width / 2f
        val centerY = height / 2f
        val spanY = height * if (strong) 0.34f else 0.24f
        val spanX = width * if (strong) 0.34f else 0.26f

        val (startX, startY, endX, endY) = when (direction) {
            ScrollDirection.DOWN -> listOf(centerX, centerY + spanY, centerX, centerY - spanY)
            ScrollDirection.UP -> listOf(centerX, centerY - spanY, centerX, centerY + spanY)
            ScrollDirection.RIGHT -> listOf(centerX + spanX, centerY, centerX - spanX, centerY)
            ScrollDirection.LEFT -> listOf(centerX - spanX, centerY, centerX + spanX, centerY)
        }

        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, if (strong) 260L else 360L))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    fun tapVisibleText(targetQuery: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val pkg = root.packageName?.toString()?.lowercase().orEmpty()
        if (isSensitivePackage(pkg)) return false

        val normalized = targetQuery.trim().lowercase()
        if (normalized.isEmpty()) return false

        val node = findMatchingNode(root, normalized) ?: return false
        if (node.isPassword) return false

        var clickable: AccessibilityNodeInfo? = node
        while (clickable != null && !clickable.isClickable) {
            clickable = clickable.parent
        }
        if (clickable != null && clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            return true
        }

        val bounds = Rect()
        node.getBoundsInScreen(bounds)
        if (!bounds.isEmpty) {
            val tapPath = Path().apply {
                moveTo(bounds.exactCenterX(), bounds.exactCenterY())
            }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(tapPath, 0L, 60L))
                .build()
            return dispatchGesture(gesture, null, null)
        }
        return false
    }

    fun selectVisibleText(targetQuery: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val pkg = root.packageName?.toString()?.lowercase().orEmpty()
        if (isSensitivePackage(pkg)) return false

        val node = findMatchingNode(root, targetQuery.trim().lowercase()) ?: return false
        if (node.isPassword) return false

        val textLength = node.text?.length ?: 0
        if (textLength > 0 && node.isEditable) {
            val args = Bundle().apply {
                putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, 0)
                putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, textLength)
            }
            if (node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, args)) return true
        }
        return node.performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS) ||
            node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
    }

    /**
     * Reads safe visible text on the current screen ONLY when explicitly requested by the user.
     * Skips password fields and sensitive banking/authenticator apps.
     */
    fun readVisibleScreenText(maxChars: Int = 520): ScreenReadResult {
        val root = rootInActiveWindow ?: return ScreenReadResult(false, "No readable screen is currently active.")
        val pkg = root.packageName?.toString()?.lowercase().orEmpty()
        if (isSensitivePackage(pkg)) {
            return ScreenReadResult(
                false,
                "For your privacy, ZADI VOICE will not read sensitive banking, payment, or security screens."
            )
        }

        val collected = mutableListOf<String>()
        var totalLength = 0
        fun traverse(node: AccessibilityNodeInfo?) {
            if (node == null || totalLength >= maxChars) return
            if (!node.isPassword && node.isVisibleToUser) {
                val snippet = node.text?.toString()?.trim().takeUnless { it.isNullOrBlank() }
                    ?: node.contentDescription?.toString()?.trim().takeUnless { it.isNullOrBlank() }
                if (snippet != null && snippet.length in 2..140 && !looksLikeOtpOrSecret(snippet)) {
                    if (collected.lastOrNull() != snippet) {
                        collected.add(snippet)
                        totalLength += snippet.length + 2
                    }
                }
            }
            for (i in 0 until node.childCount) {
                traverse(node.getChild(i))
            }
        }
        traverse(root)

        if (collected.isEmpty()) {
            return ScreenReadResult(false, "I couldn't find readable non-sensitive text on this screen.")
        }
        val summary = collected.joinToString(". ").take(maxChars)
        return ScreenReadResult(true, summary)
    }

    private fun findScrollableNode(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isScrollable && node.isVisibleToUser) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val match = findScrollableNode(child)
            if (match != null) return match
        }
        return null
    }

    private fun findMatchingNode(node: AccessibilityNodeInfo, query: String): AccessibilityNodeInfo? {
        if (node.isVisibleToUser && !node.isPassword) {
            val text = node.text?.toString()?.lowercase().orEmpty()
            val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
            if (text == query || desc == query || text.contains(query) || desc.contains(query)) {
                return node
            }
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findMatchingNode(child, query)
            if (found != null) return found
        }
        return null
    }

    private fun isSensitivePackage(pkg: String): Boolean {
        val blockedKeywords = listOf(
            "bank", "paypal", "paytm", "phonepe", "gpay", "wallet", "upi",
            "auth", "otp", "password", "keyguard", "bitwarden", "1password", "lastpass"
        )
        return blockedKeywords.any { pkg.contains(it) }
    }

    private fun looksLikeOtpOrSecret(text: String): Boolean {
        val lower = text.lowercase()
        if (lower.contains("otp") || lower.contains("one-time") || lower.contains("password") || lower.contains("cvv") || lower.contains("pin code")) {
            return true
        }
        return false
    }

    enum class ScrollDirection { UP, DOWN, LEFT, RIGHT }

    data class ScreenReadResult(val success: Boolean, val text: String)

    companion object {
        @Volatile
        var instance: ZadiAccessibilityService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()
    }
}
