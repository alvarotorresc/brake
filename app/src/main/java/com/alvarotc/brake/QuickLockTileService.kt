package com.alvarotc.brake

import com.alvarotc.brake.i18n.asString
import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.alvarotc.brake.core.QuickAction
import com.alvarotc.brake.core.QuickLock
import kotlinx.coroutines.launch

/** Quick Settings tile: lock the default profile, unlock an app lock, or open the app for a card lock. */
class QuickLockTileService : TileService() {

    override fun onStartListening() {
        visible = this
        render()
        // The process may be cold: load the persisted state, then draw it.
        QuickSurfaces.scope.launch {
            QuickSurfaces.remember((application as BrakeApp).controller.snapshot())
            QuickSurfaces.post { if (visible === this@QuickLockTileService) render() }
        }
    }

    override fun onStopListening() {
        if (visible === this) visible = null
    }

    override fun onClick() {
        when (val action = QuickLock.tile(QuickSurfaces.lastState, QuickSurfaces.lastEndsAt, System.currentTimeMillis()).action) {
            QuickAction.OPEN_APP -> openApp()
            else -> QuickSurfaces.run(this, action)
        }
        render()
    }

    fun render() {
        val tile = qsTile ?: return
        val model = QuickLock.tile(QuickSurfaces.lastState, QuickSurfaces.lastEndsAt, System.currentTimeMillis())
        tile.label = getString(R.string.app_name)
        tile.subtitle = if (QuickSurfaces.busy) getString(R.string.quick_tile_working) else model.subtitle.asString(this)
        tile.state = when {
            QuickSurfaces.busy -> Tile.STATE_UNAVAILABLE
            model.active -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        tile.icon = Icon.createWithResource(this, if (model.active) R.drawable.ic_mark_small else R.drawable.ic_mark_small_open)
        tile.updateTile()
    }

    @Suppress("DEPRECATION")
    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        /** The tile while the panel shows it, so a state change can redraw it in place. */
        @Volatile
        var visible: QuickLockTileService? = null
            private set
    }
}
