package com.alvarotc.brake.adb

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import android.util.Log
import com.alvarotc.brake.MainActivity
import com.alvarotc.brake.R
import com.alvarotc.brake.BrakeApp
import com.alvarotc.brake.core.AdbOutcome
import com.alvarotc.brake.core.PairingCode
import com.alvarotc.brake.core.UiText
import com.alvarotc.brake.core.describe
import com.alvarotc.brake.core.uiText
import com.alvarotc.brake.i18n.asString
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

sealed interface PairingState {
    data object Idle : PairingState
    data object Searching : PairingState

    /** The pairing dialog is open and its port is known; the code goes in the notification (or the app). */
    data class WaitingForCode(val port: Int, val error: UiText? = null) : PairingState
    data object Pairing : PairingState
    data object Verifying : PairingState
    data object Success : PairingState
    data class Failed(val message: UiText) : PairingState
}

/** What the UI watches. */
object PairingSession {
    private val _state = MutableStateFlow<PairingState>(PairingState.Idle)
    val state: StateFlow<PairingState> = _state
    internal fun set(s: PairingState) { _state.value = s }
    fun reset() { _state.value = PairingState.Idle }
}

/**
 * Short-lived foreground service, only while pairing: it finds the pairing port, shows a notification with an inline
 * reply for the 6-digit code (the pairing dialog closes when the user leaves Developer options), pairs, then verifies by
 * connecting and running `id`. The code is never logged.
 */
class PairingService : Service() {
    private val worker = Executors.newSingleThreadExecutor()
    private val cancelled = AtomicBoolean(false)
    private val adb get() = (application as BrakeApp).ownAdb

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> { finish(PairingState.Idle); return START_NOT_STICKY }
            ACTION_CODE -> {
                val code = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(KEY_CODE)?.toString()
                    ?: intent.getStringExtra(EXTRA_CODE)
                val current = PairingSession.state.value
                if (current !is PairingState.WaitingForCode) {
                    promote(PairingState.Searching)
                    finish(PairingState.Failed(uiText(R.string.pair_session_ended)))
                    return START_NOT_STICKY
                }
                promote(current)
                submit(code.orEmpty())
            }
            else -> {
                cancelled.set(false)
                PairingSession.set(PairingState.Searching)
                promote(PairingState.Searching)
                worker.execute { search() }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        cancelled.set(true)
        worker.shutdownNow()
    }

    private fun search() {
        val port = adb.findPairingPort(SEARCH_MS)
        when {
            cancelled.get() -> Unit
            port == null -> finish(PairingState.Failed(uiText(R.string.pair_dialog_missing)))
            else -> waiting(port, null)
        }
    }

    private fun waiting(port: Int, error: UiText?) {
        val s = PairingState.WaitingForCode(port, error)
        PairingSession.set(s)
        promote(s)
    }

    private fun submit(raw: String) {
        val state = PairingSession.state.value
        val port = (state as? PairingState.WaitingForCode)?.port ?: return
        val code = PairingCode.parse(raw)
        if (code == null) { waiting(port, uiText(R.string.pair_code_six)); return }
        PairingSession.set(PairingState.Pairing)
        promote(PairingState.Pairing)
        worker.execute { pair(port, code) }
    }

    private fun pair(port: Int, code: String) {
        val paired = runCatching { adb.manager.pair("127.0.0.1", port, code) }
            .onFailure { Log.w(TAG, "Pairing failed", it) } // The exception never carries the code.
            .getOrDefault(false)
        if (!paired) {
            waiting(port, uiText(R.string.pair_wrong_code))
            return
        }
        PairingSession.set(PairingState.Verifying)
        promote(PairingState.Verifying)
        val outcome = adb.ensureConnected()
        if (outcome != AdbOutcome.Connected) {
            finish(PairingState.Failed(uiText(R.string.pair_connect_failed, outcome.describe(true))))
            return
        }
        val id = runCatching { adb.exec("id") }.getOrDefault("")
        if ("uid=2000" in id) {
            adb.markPaired(true)
            finish(PairingState.Success)
        } else {
            finish(PairingState.Failed(uiText(R.string.pair_shell_failed)))
        }
    }

    private fun finish(state: PairingState) {
        PairingSession.set(state)
        notifyResult(state)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun notifyResult(state: PairingState) {
        val text = when (state) {
            PairingState.Success -> uiText(R.string.pair_notif_success)
            is PairingState.Failed -> state.message
            else -> return
        }
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(RESULT_ID, base().setContentTitle(getString(R.string.app_name)).setContentText(text.asString(this)).setAutoCancel(true).build())
    }

    private fun channel() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.pair_channel), NotificationManager.IMPORTANCE_HIGH).apply { setShowBadge(false) },
        )
    }

    private fun base(): Notification.Builder {
        channel()
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(open)
            .setOnlyAlertOnce(true)
    }

    private fun promote(state: PairingState) {
        val b = base().setOngoing(true)
        when (state) {
            PairingState.Idle, PairingState.Searching ->
                b.setContentTitle(getString(R.string.pair_notif_searching_title)).setContentText(getString(R.string.pair_notif_searching_text))
            is PairingState.WaitingForCode -> {
                b.setContentTitle(getString(R.string.pair_notif_code_title))
                    .setContentText(state.error?.asString(this) ?: getString(R.string.pair_notif_code_text))
                val remote = RemoteInput.Builder(KEY_CODE).setLabel(getString(R.string.pair_notif_code_label)).build()
                val reply = PendingIntent.getForegroundService(
                    this, 1, Intent(this, PairingService::class.java).setAction(ACTION_CODE),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                )
                b.addAction(Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_notification), getString(R.string.pair_notif_enter_code), reply).addRemoteInput(remote).build())
            }
            PairingState.Pairing -> b.setContentTitle(getString(R.string.pair_notif_pairing)).setContentText(getString(R.string.pair_notif_one_moment))
            PairingState.Verifying -> b.setContentTitle(getString(R.string.pair_notif_verifying)).setContentText(getString(R.string.pair_notif_one_moment))
            else -> Unit
        }
        val n = b.build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(FG_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(FG_ID, n)
    }

    companion object {
        const val ACTION_CODE = "com.alvarotc.brake.PAIR_CODE"
        const val ACTION_STOP = "com.alvarotc.brake.PAIR_STOP"
        const val EXTRA_CODE = "code"
        private const val KEY_CODE = "pairing_code"
        private const val CHANNEL = "pairing"
        private const val FG_ID = 41
        private const val RESULT_ID = 42
        private const val SEARCH_MS = 180_000L
        private const val TAG = "BrakePairing"

        fun start(context: Context) {
            context.startForegroundService(Intent(context, PairingService::class.java))
        }

        fun submitCode(context: Context, code: String) {
            context.startService(Intent(context, PairingService::class.java).setAction(ACTION_CODE).putExtra(EXTRA_CODE, code))
        }

        fun stop(context: Context) {
            context.startService(Intent(context, PairingService::class.java).setAction(ACTION_STOP))
        }
    }
}
