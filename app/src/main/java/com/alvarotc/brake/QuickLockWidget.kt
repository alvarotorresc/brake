package com.alvarotc.brake

import com.alvarotc.brake.i18n.asString
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import com.alvarotc.brake.core.QuickAction
import com.alvarotc.brake.core.QuickLock
import com.alvarotc.brake.core.WidgetModel
import kotlinx.coroutines.launch

/** Home-screen widget: lock state, profile, time since the lock, and the one button the state allows. */
class QuickLockWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = draw(context, manager, ids)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: android.os.Bundle) =
        draw(context, manager, intArrayOf(id))

    /** The process may be cold, so read the persisted state instead of assuming one. */
    private fun draw(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        QuickSurfaces.scope.launch {
            try {
                val snapshot = (context.applicationContext as BrakeApp).controller.snapshot()
                QuickSurfaces.remember(snapshot)
                QuickSurfaces.updateWidgets(context, manager, ids, snapshot)
            } finally {
                pending.finish()
            }
        }
    }
}

/** The widget's Lock now / Unlock button. Not exported: only the widget's own PendingIntent reaches it. */
class QuickLockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = when (intent.action) {
            ACTION_LOCK -> QuickAction.LOCK
            ACTION_UNLOCK -> QuickAction.UNLOCK
            else -> return
        }
        val pending = goAsync()
        QuickSurfaces.run(context, action) { pending.finish() }
    }

    companion object {
        const val ACTION_LOCK = "com.alvarotc.brake.action.QUICK_LOCK"
        const val ACTION_UNLOCK = "com.alvarotc.brake.action.QUICK_UNLOCK"
    }
}

object QuickWidgetView {
    // Fixed brand tokens (ui/theme/Color.kt); RemoteViews cannot read the Compose theme.
    private val ink = Color.parseColor("#1F1C27")
    private val chalk = Color.parseColor("#F3EEE7")
    private val mutedLight = Color.parseColor("#5D5764")
    private val mutedDark = Color.parseColor("#B4ADB3")
    private val onFlood = Color.parseColor("#E8EBFF")
    private val volt = Color.parseColor("#F4B73B")
    private val white = Color.WHITE

    fun build(context: Context, model: WidgetModel): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.quick_widget)
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        views.setOnClickPendingIntent(R.id.quick_root, open)

        views.setInt(R.id.quick_root, "setBackgroundResource", if (model.locked) R.drawable.quick_widget_bg_locked else R.drawable.quick_widget_bg_unlocked)
        // Locked: cobalt flood with light text in both themes. Unlocked: surface that follows light/dark.
        fun text(id: Int, light: Int, dark: Int) = views.setColorInt(id, "setTextColor", if (model.locked) onFlood else light, if (model.locked) onFlood else dark)
        views.setImageViewResource(R.id.quick_logo, if (model.locked) R.drawable.ic_mark_small else R.drawable.ic_mark_small_open)
        views.setColorInt(R.id.quick_logo, "setColorFilter", if (model.locked) volt else ink, if (model.locked) volt else chalk)
        text(R.id.quick_title, ink, chalk)
        text(R.id.quick_profile, mutedLight, mutedDark)
        text(R.id.quick_hint, mutedLight, mutedDark)
        views.setColorInt(R.id.quick_timer, "setTextColor", if (model.locked) white else ink, if (model.locked) white else chalk)

        views.setTextViewText(R.id.quick_title, model.title.asString(context))
        views.setTextViewText(R.id.quick_profile, model.profile)

        val start = model.timerStartMillis
        if (start != null) {
            val base = QuickLock.chronometerBase(start, System.currentTimeMillis(), SystemClock.elapsedRealtime())
            views.setChronometer(R.id.quick_timer, base, null, true)
            views.setViewVisibility(R.id.quick_timer, View.VISIBLE)
        } else {
            views.setChronometer(R.id.quick_timer, SystemClock.elapsedRealtime(), null, false)
            views.setViewVisibility(R.id.quick_timer, View.GONE)
        }

        views.setTextViewText(R.id.quick_hint, model.hint?.asString(context).orEmpty())
        views.setViewVisibility(R.id.quick_hint, if (model.hint != null) View.VISIBLE else View.GONE)

        val button = model.button
        if (button == null || button == QuickAction.OPEN_APP) {
            views.setViewVisibility(R.id.quick_button, View.GONE)
        } else {
            views.setViewVisibility(R.id.quick_button, View.VISIBLE)
            views.setTextViewText(R.id.quick_button, model.buttonLabel?.asString(context).orEmpty())
            views.setInt(R.id.quick_button, "setBackgroundResource", if (button == QuickAction.LOCK) R.drawable.quick_btn_lock else R.drawable.quick_btn_unlock)
            views.setTextColor(R.id.quick_button, if (button == QuickAction.LOCK) white else ink)
            val intent = Intent(context, QuickLockReceiver::class.java)
                .setAction(if (button == QuickAction.LOCK) QuickLockReceiver.ACTION_LOCK else QuickLockReceiver.ACTION_UNLOCK)
            views.setOnClickPendingIntent(
                R.id.quick_button,
                PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
            )
        }
        return views
    }
}
