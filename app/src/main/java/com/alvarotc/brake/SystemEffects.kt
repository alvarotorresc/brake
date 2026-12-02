package com.alvarotc.brake

import com.alvarotc.brake.i18n.asString
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.core.content.ContextCompat
import com.alvarotc.brake.core.DndAction
import com.alvarotc.brake.core.DndFilter
import com.alvarotc.brake.core.DndPolicy
import com.alvarotc.brake.core.LockNotice
import com.alvarotc.brake.core.Snapshot
import com.alvarotc.brake.core.StateStore
import com.alvarotc.brake.core.isLocked
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * What a lock does to the rest of the phone: the ongoing notification and Do Not Disturb.
 * [sync] is idempotent and driven by the persisted state, so it can run after any lock change,
 * from the app, from a card tap with the app closed, or after a reboot.
 */
class SystemEffects(context: Context) {
    private val context = context.applicationContext
    private val ds = this.context.brakeDataStore
    private val nm = this.context.getSystemService(NotificationManager::class.java)
    private val mutex = Mutex()

    suspend fun dndEnabled(): Boolean = ds.data.first()[DND_ENABLED] ?: false

    suspend fun setDndEnabled(enabled: Boolean) {
        ds.edit { it[DND_ENABLED] = enabled }
    }

    fun dndAccessGranted(): Boolean = nm.isNotificationPolicyAccessGranted

    fun notificationsAllowed(): Boolean =
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED &&
            nm.areNotificationsEnabled()

    /** True once, so the permission prompt is shown a single time (the system also stops after two denials). */
    suspend fun shouldAskNotificationPermission(): Boolean {
        if (notificationsAllowed()) return false
        val asked = ds.data.first()[NOTIFICATION_ASKED] ?: false
        if (asked) return false
        ds.edit { it[NOTIFICATION_ASKED] = true }
        return true
    }

    suspend fun sync(snapshot: Snapshot) = mutex.withLock {
        runCatching { syncNotification(LockNotice.of(snapshot)) }
        runCatching { syncDnd(snapshot.state.isLocked) }
    }

    private fun syncNotification(notice: LockNotice?) {
        if (notice == null) {
            nm.cancel(NOTIFICATION_ID)
            return
        }
        if (!notificationsAllowed()) return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, context.getString(R.string.notice_channel_name), NotificationManager.IMPORTANCE_LOW).apply {
                description = context.getString(R.string.notice_channel_desc)
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            },
        )
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        // Android 14 lets users swipe away ongoing notifications of non-foreground apps: put it back.
        val dismissed = PendingIntent.getBroadcast(
            context, 1, Intent(context, EffectsReceiver::class.java).setAction(ACTION_RESYNC),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val builder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(notice.title)
            .setContentText(notice.text.asString(context))
            .setCategory(Notification.CATEGORY_STATUS)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .setDeleteIntent(dismissed)
        notice.sinceMillis?.let { builder.setWhen(it).setShowWhen(true).setUsesChronometer(true) }
        nm.notify(NOTIFICATION_ID, builder.build())
    }

    private suspend fun syncDnd(locked: Boolean) {
        val prefs = ds.data.first()
        val ours = prefs[DND_BY_US] ?: false
        val action = DndPolicy.decide(
            enabled = prefs[DND_ENABLED] ?: false,
            locked = locked,
            accessGranted = dndAccessGranted(),
            current = currentFilter(),
            weTurnedItOn = ours,
        )
        when (action) {
            DndAction.NONE -> Unit
            DndAction.TURN_ON -> {
                // Remember first: if the process dies in between, unlock still knows it may undo it.
                ds.edit { it[DND_BY_US] = true }
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            }
            DndAction.TURN_OFF -> {
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
                ds.edit { it[DND_BY_US] = false }
            }
            DndAction.FORGET -> ds.edit { it[DND_BY_US] = false }
        }
    }

    private fun currentFilter(): DndFilter = when (nm.currentInterruptionFilter) {
        NotificationManager.INTERRUPTION_FILTER_ALL -> DndFilter.OFF
        NotificationManager.INTERRUPTION_FILTER_PRIORITY -> DndFilter.PRIORITY
        else -> DndFilter.OTHER
    }

    companion object {
        const val ACTION_RESYNC = "com.alvarotc.brake.RESYNC_EFFECTS"
        private const val CHANNEL_ID = "lock_status"
        private const val NOTIFICATION_ID = 1
        private val DND_ENABLED = booleanPreferencesKey("dnd_while_locked")
        private val DND_BY_US = booleanPreferencesKey("dnd_turned_on_by_us")
        private val NOTIFICATION_ASKED = booleanPreferencesKey("notification_permission_asked")
    }
}

/**
 * Wraps the persisted store so every saved change reaches [SystemEffects], whoever caused it
 * (button, card tap, a later timer) and whether or not the app is on screen. It never fails a save.
 */
class EffectsStateStore(private val inner: StateStore, private val effects: SystemEffects) : StateStore {
    override suspend fun load(): Snapshot = inner.load()

    override suspend fun save(snapshot: Snapshot) {
        inner.save(snapshot)
        effects.sync(snapshot)
    }
}

/** Puts the notification back when it is swiped away. */
class EffectsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != SystemEffects.ACTION_RESYNC) return
        val app = context.applicationContext as BrakeApp
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.effects.sync(DataStoreStateStore(app).load())
            } finally {
                pending.finish()
            }
        }
    }
}
