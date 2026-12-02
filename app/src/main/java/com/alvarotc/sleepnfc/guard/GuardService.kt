package com.alvarotc.sleepnfc.guard

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import com.alvarotc.sleepnfc.DataStoreStateStore
import com.alvarotc.sleepnfc.core.GuardRules
import com.alvarotc.sleepnfc.core.Snapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/**
 * Watches the screen for blocked sections and websites. The snapshot is kept in memory, updated from the store,
 * so an event never reads storage; with nothing to block it returns at once.
 */
class GuardService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile private var snapshot: Snapshot = Snapshot()

    override fun onServiceConnected() {
        super.onServiceConnected()
        scope.launch {
            DataStoreStateStore(applicationContext).changes().catch { }.collect { snapshot = it }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val active = GuardRules.active(snapshot, System.currentTimeMillis())
        if (active.isEmpty) return
        val root = rootInActiveWindow
        if (active.sections.isNotEmpty()) SectionGuard.handle(this, event, root, active.sections)
        if (active.domains.isNotEmpty()) WebGuard.handle(this, event, root, active.domains)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
