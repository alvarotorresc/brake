package com.alvarotc.sleepnfc.guard

import android.accessibilityservice.AccessibilityService
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.alvarotc.sleepnfc.core.BackCooldown
import com.alvarotc.sleepnfc.core.Browsers
import com.alvarotc.sleepnfc.core.Domains

/** Reads the browser URL bar and backs out of blocked domains. Returns true when it acted. */
object WebGuard {
    private const val COOLDOWN_MILLIS = 1_500L
    private const val MAX_WALK_NODES = 500
    private val cooldown = BackCooldown(COOLDOWN_MILLIS) { SystemClock.elapsedRealtime() }

    fun handle(
        service: AccessibilityService,
        event: AccessibilityEvent,
        root: AccessibilityNodeInfo?,
        domains: Set<String>,
    ): Boolean {
        val pkg = event.packageName?.toString() ?: return false
        val spec = Browsers.specs[pkg] ?: return false
        val bar = findUrlBar(root, spec.urlBarViewId) ?: return false
        if (bar.isFocused) return false
        val url = Browsers.urlFrom(spec, bar.text?.toString(), bar.contentDescription?.toString()) ?: return false
        val host = Domains.hostOf(url) ?: return false
        if (!Domains.isBlocked(host, domains)) return false
        if (!cooldown.tryAcquire(pkg)) return false
        return service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
    }

    private fun findUrlBar(root: AccessibilityNodeInfo?, viewId: String): AccessibilityNodeInfo? {
        if (root == null) return null
        root.findAccessibilityNodeInfosByViewId(viewId).firstOrNull()?.let { return it }
        // Package-prefixed ids are reliable through the platform lookup; only bare test tags need the walk.
        return if (':' in viewId) null else walk(root, viewId)
    }

    /** Bounded depth-first search by view id, for when the platform lookup finds nothing (e.g. Compose test tags). */
    private fun walk(root: AccessibilityNodeInfo, viewId: String): AccessibilityNodeInfo? {
        val pending = ArrayDeque(listOf(root))
        var visited = 0
        while (pending.isNotEmpty() && visited < MAX_WALK_NODES) {
            val node = pending.removeLast()
            visited++
            if (node.viewIdResourceName == viewId) return node
            for (i in 0 until node.childCount) node.getChild(i)?.let(pending::addLast)
        }
        return null
    }
}
