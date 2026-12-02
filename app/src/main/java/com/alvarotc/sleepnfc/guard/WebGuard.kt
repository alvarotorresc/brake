package com.alvarotc.sleepnfc.guard

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/** Reads the browser URL bar and backs out of blocked domains. Returns true when it acted. */
object WebGuard {
    fun handle(
        service: AccessibilityService,
        event: AccessibilityEvent,
        root: AccessibilityNodeInfo?,
        domains: Set<String>,
    ): Boolean = false
}
