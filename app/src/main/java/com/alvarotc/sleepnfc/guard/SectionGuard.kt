package com.alvarotc.sleepnfc.guard

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.alvarotc.sleepnfc.core.Cooldown
import com.alvarotc.sleepnfc.core.Section
import com.alvarotc.sleepnfc.core.SectionTable

/** Detects blocked in-app sections (Reels, Shorts) and backs out of them. Returns true when it acted. */
object SectionGuard {
    private const val COOLDOWN_MILLIS = 1_500L
    private val cooldown = Cooldown(COOLDOWN_MILLIS)

    fun handle(
        service: AccessibilityService,
        event: AccessibilityEvent,
        root: AccessibilityNodeInfo?,
        sections: Set<Section>,
    ): Boolean {
        val pkg = event.packageName?.toString() ?: return false
        val specs = SectionTable.forPackage(pkg, sections)
        if (specs.isEmpty() || root == null || root.packageName?.toString() != pkg) return false
        val open = specs.any { spec -> spec.markerIds.any { visible(root, it) } }
        if (!open || !cooldown.tryAcquire(pkg)) return false
        return service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
    }

    private fun visible(root: AccessibilityNodeInfo, id: String): Boolean =
        root.findAccessibilityNodeInfosByViewId(id).any { it.isVisibleToUser }
}
