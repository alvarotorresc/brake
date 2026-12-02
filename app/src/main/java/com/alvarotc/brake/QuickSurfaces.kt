package com.alvarotc.brake

import com.alvarotc.brake.i18n.asString
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.TileService
import android.widget.Toast
import com.alvarotc.brake.core.LockState
import com.alvarotc.brake.core.QuickAction
import com.alvarotc.brake.core.QuickLock
import com.alvarotc.brake.core.Snapshot
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Keeps the Quick Settings tile and the home-screen widget in step with the lock, and runs their taps.
 * Everything here works on a cold process: it goes through [BrakeApp.controller] like the activity does.
 */
object QuickSurfaces {
    /** Not tied to a service or receiver: a lock that is already enforcing must reach its save. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val main = Handler(Looper.getMainLooper())
    private val running = AtomicBoolean(false)

    /** Last state seen by [refresh]; lets the tile decide a tap synchronously. A stale value is harmless (the controller is idempotent). */
    @Volatile
    var lastState: LockState = LockState.UNLOCKED
        private set

    /** End of the running timed lock seen by [refresh], so the tile never offers an unlock the app would refuse. */
    @Volatile
    var lastEndsAt: Long? = null
        private set

    fun remember(snapshot: Snapshot) {
        lastState = snapshot.state
        lastEndsAt = snapshot.lockEndsAtMillis
    }

    /** A tile or widget lock/unlock is enforcing (Shizuku or ADB can take seconds). */
    val busy: Boolean get() = running.get()

    /** Called with every saved snapshot (see DataStoreStateStore) and after each quick action. */
    fun refresh(context: Context, snapshot: Snapshot) {
        val app = context.applicationContext
        remember(snapshot)
        // A tile that is on screen is already listening, so ask it to redraw; otherwise wake it.
        post { QuickLockTileService.visible?.render() }
        TileService.requestListeningState(app, ComponentName(app, QuickLockTileService::class.java))
        val manager = AppWidgetManager.getInstance(app)
        val ids = manager.getAppWidgetIds(ComponentName(app, QuickLockWidget::class.java))
        if (ids.isNotEmpty()) updateWidgets(app, manager, ids, snapshot)
    }

    fun updateWidgets(context: Context, manager: AppWidgetManager, ids: IntArray, snapshot: Snapshot) {
        manager.updateAppWidget(ids, QuickWidgetView.build(context, QuickLock.widget(snapshot, System.currentTimeMillis())))
    }

    /** Locks the default profile or unlocks an app lock, like the buttons in the app. OPEN_APP is the caller's job. */
    fun run(context: Context, action: QuickAction, onDone: () -> Unit = {}) {
        val app = context.applicationContext as BrakeApp
        if (action == QuickAction.OPEN_APP || !running.compareAndSet(false, true)) {
            onDone()
            return
        }
        scope.launch {
            try {
                val outcome = if (action == QuickAction.LOCK) app.controller.lockFromApp() else app.controller.unlockFromApp()
                QuickLock.message(outcome)?.let { toast(app, it.asString(app)) }
            } catch (e: Exception) {
                toast(app, QuickLock.failure(e).asString(app))
            } finally {
                running.set(false)
                runCatching { refresh(app, app.controller.snapshot()) }
                onDone()
            }
        }
    }

    fun toast(context: Context, message: String) {
        main.post { Toast.makeText(context.applicationContext, message, Toast.LENGTH_LONG).show() }
    }

    fun post(block: () -> Unit) {
        main.post(block)
    }
}
