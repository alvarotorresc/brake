package com.alvarotc.sleepnfc

import android.app.Application
import android.nfc.NfcAdapter
import android.nfc.Tag
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.alvarotc.sleepnfc.core.LockController
import com.alvarotc.sleepnfc.core.LockState
import com.alvarotc.sleepnfc.core.Mode
import com.alvarotc.sleepnfc.core.Outcome
import com.alvarotc.sleepnfc.core.Reason
import com.alvarotc.sleepnfc.core.SecretHasher
import com.alvarotc.sleepnfc.core.Snapshot
import kotlinx.coroutines.Dispatchers
import rikka.shizuku.Shizuku
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the next card tap is for. NONE = plain lock/unlock toggle. */
enum class Pending { NONE, PAIR, REGENERATE, REMOVE_OWNER, AUTHORIZE_REPAIR }

data class UiState(
    val loaded: Boolean = false,
    val mode: Mode = Mode.SHIZUKU_NOT_INSTALLED,
    val nfcAvailable: Boolean = true,
    val nfcEnabled: Boolean = true,
    val snapshot: Snapshot = Snapshot(),
    val apps: List<AppEntry> = emptyList(),
    val pending: Pending = Pending.NONE,
    val message: String? = null,
    val newCodes: List<String>? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SleepApp
    private val controller: LockController = app.controller

    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui

    private val shizukuListener = object : Shizuku.OnBinderReceivedListener, Shizuku.OnBinderDeadListener,
        Shizuku.OnRequestPermissionResultListener {
        override fun onBinderReceived() = refresh()
        override fun onBinderDead() = refresh()
        override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) = refresh(reapply = true)
    }

    init {
        Shizuku.addBinderReceivedListenerSticky(shizukuListener)
        Shizuku.addBinderDeadListener(shizukuListener)
        Shizuku.addRequestPermissionResultListener(shizukuListener)
        refresh(reapply = true)
    }

    override fun onCleared() {
        Shizuku.removeBinderReceivedListener(shizukuListener)
        Shizuku.removeBinderDeadListener(shizukuListener)
        Shizuku.removeRequestPermissionResultListener(shizukuListener)
    }

    fun requestShizukuPermission() {
        try {
            Shizuku.requestPermission(REQUEST_SHIZUKU)
        } catch (e: Exception) {
            post("Cannot request Shizuku permission: ${e.message}")
        }
    }

    fun refresh(reapply: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            val mode = app.currentMode()
            var message: String? = null
            if (mode.ready) {
                try {
                    if (mode == Mode.DEVICE_OWNER) app.deviceOwner.protectSelf()
                    if (reapply) controller.reapply()
                } catch (e: Exception) {
                    message = "Could not apply policies: ${e.message}"
                }
            }
            val apps = withContext(Dispatchers.IO) { AppRepository.blockableApps(app) }
            val adapter = NfcAdapter.getDefaultAdapter(app)
            val snap = controller.snapshot()
            _ui.update {
                it.copy(
                    loaded = true,
                    mode = mode,
                    nfcAvailable = adapter != null,
                    nfcEnabled = adapter?.isEnabled == true,
                    snapshot = snap,
                    apps = apps,
                    message = message ?: it.message,
                )
            }
        }
    }

    private fun reloadSnapshot(block: (UiState) -> UiState = { it }) {
        viewModelScope.launch(Dispatchers.IO) {
            val snap = controller.snapshot()
            _ui.update { block(it.copy(snapshot = snap)) }
        }
    }

    fun dismissMessage() = _ui.update { it.copy(message = null) }

    fun dismissCodes() = _ui.update { it.copy(newCodes = null) }

    fun setPending(p: Pending) = _ui.update { it.copy(pending = p, message = null) }

    fun toggleApp(pkg: String, checked: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = controller.snapshot().blocked
            val next = if (checked) current + pkg else current - pkg
            report(controller.setBlocked(next)) { "List updated" }
            reloadSnapshot()
        }
    }

    fun lockFromApp() = guarded {
        report(controller.lockFromApp()) { "Locked from app" }
    }

    fun unlockFromApp() = guarded {
        report(controller.unlockFromApp()) { "Unlocked" }
    }

    fun unlockWithCode(code: String) = guarded {
        report(controller.unlockWithCode(code)) { "Emergency code accepted. You may now pair a new card." }
    }

    fun setHardening(enabled: Boolean) = guarded {
        report(controller.setHardening(enabled)) { if (enabled) "Hardening ON" else "Hardening OFF" }
    }

    /** Called from the NFC callback / intent (any thread). */
    fun onTag(tag: Tag, prefetchedSecret: ByteArray? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            guardedSuspend {
                val pending = _ui.value.pending
                if (pending == Pending.PAIR) {
                    pair(tag)
                } else {
                    val secret = prefetchedSecret ?: withContext(Dispatchers.IO) { NfcCodec.read(tag) }
                    if (secret == null) {
                        post("Not a SleepNFC card (or unreadable). Nothing changed.")
                    } else {
                        handleSecret(pending, secret)
                    }
                }
            }
        }
    }

    private suspend fun handleSecret(pending: Pending, secret: ByteArray) {
        when (pending) {
            Pending.NONE -> report(controller.tapCard(secret)) {
                if (it == LockState.UNLOCKED) "Unlocked with card" else "Locked via NFC"
            }
            Pending.REGENERATE -> {
                val r = controller.regenerateCodes(secret)
                report(r) { "New emergency codes generated. Old ones no longer work." }
                if (r is Outcome.Success) _ui.update { it.copy(newCodes = r.value, pending = Pending.NONE) }
            }
            Pending.REMOVE_OWNER -> {
                val r = controller.removeDeviceOwner(secret)
                report(r) { "Device owner removed. You can uninstall SleepNFC now." }
                if (r is Outcome.Success) {
                    _ui.update { it.copy(pending = Pending.NONE) }
                    refresh()
                }
            }
            Pending.AUTHORIZE_REPAIR -> {
                val r = controller.authorizeRepair(secret)
                if (r is Outcome.Success) {
                    _ui.update { it.copy(pending = Pending.PAIR, message = "Card accepted. Tap the NEW card to pair it.") }
                } else {
                    report(r) { "" }
                }
            }
            Pending.PAIR -> Unit
        }
        reloadSnapshot()
    }

    private suspend fun pair(tag: Tag) {
        val secret = SecretHasher.randomBytes(NfcCodec.SECRET_SIZE)
        val written = withContext(Dispatchers.IO) { NfcCodec.write(tag, secret) }
        if (written != NfcCodec.WriteResult.OK) {
            post("Could not write the card: $written. Nothing changed; try again.")
            return
        }
        val r = controller.pairCard(secret)
        report(r) { "Card paired" }
        if (r is Outcome.Success) {
            _ui.update {
                it.copy(pending = Pending.NONE, newCodes = r.value.takeIf { codes -> codes.isNotEmpty() })
            }
        }
        reloadSnapshot()
    }

    private fun <T> report(outcome: Outcome<T>, success: (T) -> String) {
        when (outcome) {
            is Outcome.Denied -> post(describe(outcome.reason))
            is Outcome.Success -> {
                val base = success(outcome.value)
                val failed = outcome.failedPackages
                post(if (failed.isEmpty()) base else "$base. WARNING, could not change: ${failed.joinToString()}")
            }
        }
    }

    private fun post(message: String) = _ui.update { it.copy(message = message) }

    private fun guarded(block: suspend () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            guardedSuspend(block)
            reloadSnapshot()
        }
    }

    private suspend fun guardedSuspend(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            post("Error: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private companion object {
        const val REQUEST_SHIZUKU = 4711
    }

    private fun describe(r: Reason): String = when (r) {
        Reason.WRONG_CARD -> "Wrong card. Nothing changed."
        Reason.NO_CARD -> "No card paired yet."
        Reason.WRONG_CODE -> "Invalid or already used code."
        Reason.LOCKED -> "Not possible while locked."
        Reason.NOT_LOCKED -> "Not locked."
        Reason.NOT_UNLOCKED -> "Only possible while unlocked."
        Reason.NEEDS_CARD_OR_CODE -> "Locked via NFC: only the card or an emergency code can unlock."
        Reason.EMPTY_LIST -> "Select at least one app to block first."
        Reason.PROTECTED_PACKAGE -> "That app cannot be blocked."
        Reason.PAIRING_NOT_ALLOWED -> "A card is already paired. Tap the current card or use an emergency code to replace it."
        Reason.INVALID_SECRET -> "Invalid secret."
    }
}
