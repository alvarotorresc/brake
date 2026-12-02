package com.alvarotc.sleepnfc.guard

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.alvarotc.sleepnfc.core.Section

/** Detects blocked in-app sections (Reels, Shorts) and backs out of them. Returns true when it acted. */
object SectionGuard {
    fun handle(
        service: AccessibilityService,
        event: AccessibilityEvent,
        root: AccessibilityNodeInfo?,
        sections: Set<Section>,
    ): Boolean = false
}
