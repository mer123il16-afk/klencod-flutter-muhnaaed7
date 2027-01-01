package com.hind.aicontrol

import android.accessibilityservice.AccessibilityService
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/** Writes only a user-approved one-shot text into the selected app. */
class HindAccessibilityService : AccessibilityService() {
    @Volatile private var pendingPackage: String? = null
    @Volatile private var pendingText: String? = null
    @Volatile private var pendingUntil: Long = 0L
    @Volatile private var wroteText = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        prefs("خدمة التحكم متصلة وجاهزة.")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val target = pendingPackage ?: return
        val text = pendingText ?: return
        if (System.currentTimeMillis() > pendingUntil) {
            cancelPendingText()
            prefs("انتهت مهلة البحث عن خانة الكتابة. افتح خانة الإدخال ثم أعد المحاولة.")
            return
        }
        if (event?.packageName?.toString() != target) return
        if (event.eventType !in setOf(
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                AccessibilityEvent.TYPE_VIEW_FOCUSED
            )) return

        val root = rootInActiveWindow ?: return
        val candidates = mutableListOf<AccessibilityNodeInfo>()
        collectEditables(root, candidates)
        val node = candidates.firstOrNull { it.isFocused && it.isVisibleToUser && it.isEnabled }
            ?: candidates.firstOrNull { it.isVisibleToUser && it.isEnabled }
            ?: return
        prefs("جارٍ الكتابة داخل التطبيق المحدد…")
        val success = try {
            node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
            }
            node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        } catch (_: Exception) { false }

        if (success && !wroteText) {
            wroteText = true
            prefs("تمت كتابة النص في $target. راجعه واضغط إرسال بنفسك.")
            cancelPendingText()
        }
    }

    override fun onInterrupt() { cancelPendingText() }

    fun armTextEntry(packageName: String, text: String): Boolean {
        if (text.isBlank() || packageName.isBlank()) return false
        pendingPackage = packageName
        pendingText = text
        pendingUntil = System.currentTimeMillis() + 30_000L
        wroteText = false
        prefs("جارٍ الوصول إلى التطبيق المحدد…")
        return true
    }

    fun cancelPendingText() {
        pendingPackage = null
        pendingText = null
        pendingUntil = 0L
    }

    private fun collectEditables(node: AccessibilityNodeInfo, out: MutableList<AccessibilityNodeInfo>) {
        if (node.isEditable) out.add(node)
        for (i in 0 until node.childCount) node.getChild(i)?.let { collectEditables(it, out) }
    }

    private fun prefs(message: String) {
        getSharedPreferences("hind_tasks", MODE_PRIVATE).edit().putString("last_result", message).apply()
    }

    companion object {
        @Volatile var instance: HindAccessibilityService? = null
            private set
    }
}
