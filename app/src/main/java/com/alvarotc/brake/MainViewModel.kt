package com.alvarotc.brake

import android.app.Application
import android.nfc.NfcAdapter
import android.nfc.Tag
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.alvarotc.brake.core.AdbOutcome
import com.alvarotc.brake.core.EnforcerUnavailableException
import com.alvarotc.brake.core.FeedbackEvent
import com.alvarotc.brake.core.FeedbackEvents
import com.alvarotc.brake.core.FeedbackSettings
import com.alvarotc.brake.core.LockController
import com.alvarotc.brake.guard.GuardEnabler
import com.alvarotc.brake.core.describe
import com.alvarotc.brake.core.LockState
import com.alvarotc.brake.core.Mode
import com.alvarotc.brake.core.isLocked
import com.alvarotc.brake.core.Outcome
import com.alvarotc.brake.core.Profile
import com.alvarotc.brake.core.Reason
import com.alvarotc.brake.core.Schedule
import com.alvarotc.brake.core.Section
import com.alvarotc.brake.core.SecretHasher
import com.alvarotc.brake.core.Snapshot
import com.alvarotc.brake.core.StatsFormat
import com.alvarotc.brake.core.TapGate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import rikka.shizuku.Shizuku
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** An enforcement call is running (Shizuku bind plus suspend can take seconds on a cold process). */
enum class Busy { NONE, LOCKING, UNLOCKING }

/** What a lock/unlock request is about to do, from the state it starts in. */
fun busyFor(locked: Boolean): Busy = if (locked) Busy.UNLOCKING else Busy.LOCKING

/** What the next card tap is for. NONE = plain lock/unlock toggle. */
enum class Pending { NONE, PAIR, REGENERATE, REMOVE_OWNER, AUTHORIZE_REPAIR }

/** Own-connection status for the Connection row and the connect screen. */
data class AdbUi(
    val paired: Boolean = false,
    val connected: Boolean = false,
    val onWifi: Boolean = true,
    val secureSettings: Boolean = false,
)

/** The card was tapped on a lock with a chosen duration: ask before ending it. */
data class EarlyUnlock(val remainingMillis: Long, val plannedMillis: Long)

data class UiState(
    val adb: AdbUi = AdbUi(),
    /** The message is a failed lock/unlock that "Try again" can repeat. */
    val canRetry: Boolean = false,
    val loaded: Boolean = false,
    val mode: Mode = Mode.SHIZUKU_NOT_INSTALLED,
    val nfcAvailable: Boolean = true,
    val nfcEnabled: Boolean = true,
    val snapshot: Snapshot = Snapshot(),
    val apps: List<AppEntry> = emptyList(),
    val pending: Pending = Pending.NONE,
    val message: String? = null,
    val newCodes: List<String>? = null,
    /** Profile picked on Home for the next app lock. Null or stale means the default one. */
    val selectedProfileId: String? = null,
    val busy: Busy = Busy.NONE,
    /** How long the next app lock lasts. Null means until someone unlocks. */
    val selectedDurationMillis: Long? = null,
    val earlyUnlock: EarlyUnlock? = null,
    /** "Turn on Do Not Disturb while locked", and whether the system lets us change Do Not Disturb. */
    val dndWhileLocked: Boolean = false,
    val dndAccess: Boolean = false,
    /** The accessibility service that blocks sections and websites is switched on. */
    val guardOn: Boolean = false,
) {
    /** Profile the app button would lock right now. */
    val selectedProfile: Profile
        get() = selectedProfileId?.let(snapshot::profile) ?: snapshot.defaultProfile
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as BrakeApp
    private val controller: LockController = app.controller

    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui

    private val feedback get() = app.feedback

    /** The Sounds and Haptics switches. */
    val feedbackSettings: StateFlow<FeedbackSettings> get() = feedback.settings

    fun setSoundsEnabled(enabled: Boolean) = feedback.setSounds(enabled)

    fun setHapticsEnabled(enabled: Boolean) = feedback.setHaptics(enabled)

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

    /**
     * Publishes the persisted state first, so the first frame never waits on Shizuku or the app list.
     * Re-applying policies (which may bind the Shizuku service) and the app scan follow.
     */
    fun refresh(reapply: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            val mode = app.currentMode()
            val adbUi = adbStatus()
            val adapter = NfcAdapter.getDefaultAdapter(app)
            _ui.update {
                it.copy(
                    loaded = true,
                    mode = mode,
                    adb = adbUi,
                    nfcAvailable = adapter != null,
                    nfcEnabled = adapter?.isEnabled == true,
                    snapshot = controller.snapshot(),
                    dndWhileLocked = app.effects.dndEnabled(),
                    dndAccess = app.effects.dndAccessGranted(),
                )
            }
            var message: String? = null
            if (mode.ready) {
                try {
                    if (mode == Mode.DEVICE_OWNER) app.deviceOwner.protectSelf()
                    // Own ADB connects on demand (a lock/unlock or "Connect now"), never just for opening the app.
                    if (reapply && mode != Mode.OWN_ADB) controller.reapply()
                } catch (e: Exception) {
                    message = "Could not apply policies: ${e.message}"
                }
            }
            // Timed locks that came due while the app was closed end now, and the alarm is armed again.
            if (mode.ready) app.lockAlarms.tickAndRearm()
            GuardEnabler.ensure(app)
            _ui.update { it.copy(guardOn = GuardEnabler.isEnabled(app)) }
            val apps = AppRepository.blockableApps(app)
            val snap = controller.snapshot()
            // Catches up with changes made while the app was away (access granted, notification allowed).
            app.effects.sync(snap)
            _ui.update { it.copy(snapshot = snap, apps = apps, message = message ?: it.message) }
        }
    }

    private fun adbStatus() = AdbUi(
        paired = app.ownAdb.isPaired(),
        connected = app.ownAdb.isConnected(),
        onWifi = app.ownAdb.onWifi(),
        secureSettings = app.ownAdb.hasSecureSettings(),
    )

    fun refreshAdb() {
        viewModelScope.launch(Dispatchers.IO) { _ui.update { it.copy(adb = adbStatus(), mode = app.currentMode()) } }
    }

    /** Connects now (Settings > Connection) so the pill and the next lock/unlock are ready. */
    fun connectAdbNow() {
        viewModelScope.launch(Dispatchers.IO) {
            val outcome = app.ownAdb.ensureConnected()
            _ui.update { it.copy(adb = adbStatus()) }
            if (outcome == AdbOutcome.Connected) feedback.play(FeedbackEvent.CONNECTION_ESTABLISHED)
            post(if (outcome == AdbOutcome.Connected) "Connected" else outcome.describe(unlocking = true))
        }
    }

    /** Pairing finished: pick the new mode and clear stale messages. */
    fun onPaired() {
        refresh()
        _ui.update { it.copy(message = null, canRetry = false) }
    }

    private fun reloadSnapshot(block: (UiState) -> UiState = { it }) {
        viewModelScope.launch(Dispatchers.IO) {
            val snap = controller.snapshot()
            // Every change of lock, schedule or timer goes through here: keep the alarm in step.
            runCatching { app.lockAlarms.rearm(snap) }
            _ui.update { block(it.copy(snapshot = snap)) }
        }
    }

    /** The countdown on Home reached zero: end the lock now instead of waiting for the alarm. */
    fun onTimerElapsed() {
        viewModelScope.launch(Dispatchers.IO) {
            val before = controller.snapshot()
            runCatching { app.lockAlarms.tickAndRearm() }
            if (FeedbackEvents.pauseEnded(before, controller.snapshot())) feedback.play(FeedbackEvent.PAUSE_END)
            reloadSnapshot()
        }
    }

    fun dismissMessage() = _ui.update { it.copy(message = null, canRetry = false) }

    private var retryAction: (() -> Unit)? = null

    fun retry() {
        val action = retryAction ?: return
        dismissMessage()
        action()
    }

    fun dismissCodes() = _ui.update { it.copy(newCodes = null) }

    fun setPending(p: Pending) = _ui.update { it.copy(pending = p, message = null) }

    fun selectProfile(id: String) = _ui.update { it.copy(selectedProfileId = id) }

    fun selectDuration(millis: Long?) = _ui.update { it.copy(selectedDurationMillis = millis) }

    fun toggleApp(profileId: String, pkg: String, checked: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = controller.snapshot().profile(profileId)?.apps ?: emptySet()
            val next = if (checked) current + pkg else current - pkg
            report(controller.setProfileApps(profileId, next)) { "List updated" }
            reloadSnapshot()
        }
    }

    fun setProfileSections(id: String, sections: Set<Section>) = guarded {
        saved(controller.setProfileSections(id, sections), "Sections updated")
    }

    fun setProfileDomains(id: String, domains: Set<String>) = guarded {
        saved(controller.setProfileDomains(id, domains), "Websites updated")
    }

    fun setAlwaysSections(sections: Set<Section>) = guarded {
        saved(controller.setAlwaysSections(sections), "Sections updated")
    }

    fun setAlwaysDomains(domains: Set<String>) = guarded {
        saved(controller.setAlwaysDomains(domains), "Websites updated")
    }

    /** After a sections or websites change is saved, makes sure the service that enforces it is on. */
    private suspend fun saved(outcome: Outcome<Unit>, message: String) {
        report(outcome) { message }
        if (outcome is Outcome.Success) {
            GuardEnabler.ensure(app)
            _ui.update { it.copy(guardOn = GuardEnabler.isEnabled(app)) }
        }
    }

    /** Settings button: turns the service on. Returns false when that needs the user (no WRITE_SECURE_SETTINGS). */
    suspend fun turnOnGuard(): Boolean {
        val on = withContext(Dispatchers.IO) { GuardEnabler.turnOn(app) }
        _ui.update { it.copy(guardOn = GuardEnabler.isEnabled(app)) }
        return on
    }

    /** Creates a profile and picks it on Home. */
    fun createProfile(name: String) = guarded {
        val r = controller.createProfile(name)
        report(r) { "Profile created" }
        if (r is Outcome.Success) _ui.update { it.copy(selectedProfileId = r.value) }
    }

    fun renameProfile(id: String, name: String) = guarded {
        report(controller.renameProfile(id, name)) { "Profile renamed" }
    }

    fun deleteProfile(id: String) = guarded {
        report(controller.deleteProfile(id)) { "Profile deleted" }
    }

    fun setDefaultProfile(id: String) = guarded {
        report(controller.setDefaultProfile(id)) { "The card now locks this profile" }
    }

    fun lockFromApp() = guarded(Busy.LOCKING) {
        val duration = _ui.value.selectedDurationMillis
        val r = controller.lockFromApp(_ui.value.selectedProfile.id, duration)
        if (r is Outcome.Success) feedback.play(FeedbackEvent.LOCK_FROM_APP)
        report(r) {
            if (duration != null) "Locked for ${StatsFormat.remaining(duration)}" else "Locked from app"
        }
    }

    fun startPause() = guarded {
        val r = controller.startPause()
        if (r is Outcome.Success) feedback.play(FeedbackEvent.PAUSE_START)
        report(r) { "Paused for 5 minutes" }
    }

    fun setPauseAllowed(id: String, allowed: Boolean) = guarded {
        val r = controller.setPauseAllowed(id, allowed)
        if (r is Outcome.Success) feedback.play(toggle(allowed))
        report(r) { if (allowed) "Pause allowed" else "Pause turned off" }
    }

    fun setStrict(durationMillis: Long) = guarded {
        val r = controller.setStrict(durationMillis)
        if (r is Outcome.Success) feedback.play(FeedbackEvent.STRICT_ON)
        report(r) { "Strict mode is on for ${StatsFormat.remaining(durationMillis)}" }
    }

    fun setProfileSchedule(id: String, schedule: Schedule?) = guarded {
        report(controller.setProfileSchedule(id, schedule)) { if (schedule == null) "Schedule removed" else "Schedule saved" }
    }

    // The card's secret waits here, in memory only, while the confirmation is on screen.
    private var earlySecret: ByteArray? = null
    private var earlyExpiry: Job? = null

    private fun askEarlyUnlock(secret: ByteArray, ask: Outcome.NeedsConfirmation) {
        clearEarlySecret()
        earlySecret = secret.copyOf()
        _ui.update { it.copy(earlyUnlock = EarlyUnlock(ask.remainingMillis, ask.plannedMillis)) }
        earlyExpiry = viewModelScope.launch {
            delay(EARLY_UNLOCK_WINDOW)
            cancelEarlyUnlock()
        }
    }

    private fun clearEarlySecret() {
        earlyExpiry?.cancel()
        earlyExpiry = null
        earlySecret?.fill(0)
        earlySecret = null
    }

    fun cancelEarlyUnlock() {
        clearEarlySecret()
        _ui.update { it.copy(earlyUnlock = null) }
    }

    fun confirmEarlyUnlock() {
        val secret = earlySecret?.copyOf()
        cancelEarlyUnlock()
        if (secret == null) return
        viewModelScope.launch(Dispatchers.IO) {
            _ui.update { it.copy(busy = Busy.UNLOCKING) }
            try {
                guardedSuspend {
                    val r = controller.confirmEarlyUnlock(secret)
                    FeedbackEvents.forCardTap(r)?.let(feedback::play)
                    report(r) { "Unlocked with card" }
                }
            } finally {
                secret.fill(0)
                _ui.update { it.copy(busy = Busy.NONE) }
            }
            reloadSnapshot()
        }
    }

    fun unlockFromApp() = guarded(Busy.UNLOCKING) {
        val r = controller.unlockFromApp()
        if (r is Outcome.Success) feedback.play(FeedbackEvent.UNLOCK_FROM_APP)
        report(r) { "Unlocked" }
    }

    fun unlockWithCode(code: String) = guarded(if (_ui.value.snapshot.state.isLocked) Busy.UNLOCKING else Busy.NONE) {
        val wasLocked = _ui.value.snapshot.state.isLocked
        val r = controller.unlockWithCode(code)
        when {
            r is Outcome.Success && wasLocked -> feedback.play(FeedbackEvent.UNLOCK_FROM_APP)
            r is Outcome.Denied -> FeedbackEvents.forDenial(r.reason)?.let(feedback::play)
        }
        report(r) { "Emergency code accepted. You may now pair a new card." }
    }

    fun setHardening(enabled: Boolean) = guarded {
        val r = controller.setHardening(enabled)
        if (r is Outcome.Success) feedback.play(toggle(enabled))
        report(r) { if (enabled) "Hardening ON" else "Hardening OFF" }
    }

    fun setDndWhileLocked(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            app.effects.setDndEnabled(enabled)
            app.effects.sync(controller.snapshot())
            _ui.update { it.copy(dndWhileLocked = enabled) }
            feedback.play(toggle(enabled))
        }
    }

    /** True when the notification permission should be requested now (once, and only if it is missing). */
    suspend fun shouldAskNotificationPermission(): Boolean = app.effects.shouldAskNotificationPermission()

    /** The permission answer arrived: show the notification if a lock is on. */
    fun onNotificationPermissionResult() {
        viewModelScope.launch(Dispatchers.IO) { app.effects.sync(controller.snapshot()) }
    }
    private val tapGate = TapGate(System::currentTimeMillis)

    /** Called from the NFC callback / intent (any thread). */
    fun onTag(tag: Tag, prefetchedSecret: ByteArray? = null) {
        // One physical tap can reach us twice (launch intent + reader mode): only the first counts.
        if (!tapGate.tryStart()) return
        viewModelScope.launch(Dispatchers.IO) {
            try { guardedSuspend {
                val pending = _ui.value.pending
                if (pending == Pending.PAIR) {
                    pair(tag)
                } else {
                    val secret = prefetchedSecret ?: withContext(Dispatchers.IO) { NfcCodec.read(tag) }
                    if (secret == null) {
                        feedback.play(FeedbackEvent.KEY_REJECTED)
                        post("Not a Brake card (or unreadable). Nothing changed.")
                    } else {
                        handleSecret(pending, secret)
                    }
                }
            } } finally { tapGate.finish() }
        }
    }

    private suspend fun handleSecret(pending: Pending, secret: ByteArray) {
        when (pending) {
            Pending.NONE -> {
                _ui.update { it.copy(busy = busyFor(it.snapshot.state.isLocked)) }
                val r = try { controller.tapCard(secret) } finally { _ui.update { it.copy(busy = Busy.NONE) } }
                FeedbackEvents.forCardTap(r)?.let(feedback::play)
                if (r is Outcome.NeedsConfirmation) askEarlyUnlock(secret, r)
                else report(r) { if (it == LockState.UNLOCKED) "Unlocked with card" else "Locked via NFC" }
            }
            Pending.REGENERATE -> {
                val r = controller.regenerateCodes(secret)
                rejectIfWrongKey(r)
                report(r) { "New emergency codes generated. Old ones no longer work." }
                if (r is Outcome.Success) _ui.update { it.copy(newCodes = r.value, pending = Pending.NONE) }
            }
            Pending.REMOVE_OWNER -> {
                val r = controller.removeDeviceOwner(secret)
                rejectIfWrongKey(r)
                report(r) { "Device owner removed. You can uninstall Brake now." }
                if (r is Outcome.Success) {
                    _ui.update { it.copy(pending = Pending.NONE) }
                    refresh()
                }
            }
            Pending.AUTHORIZE_REPAIR -> {
                val r = controller.authorizeRepair(secret)
                rejectIfWrongKey(r)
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
        if (r is Outcome.Success) feedback.play(FeedbackEvent.KEY_PAIRED)
        report(r) { "Card paired" }
        if (r is Outcome.Success) {
            _ui.update {
                it.copy(pending = Pending.NONE, newCodes = r.value.takeIf { codes -> codes.isNotEmpty() })
            }
        }
        reloadSnapshot()
    }

    private fun toggle(on: Boolean) = if (on) FeedbackEvent.TOGGLE_ON else FeedbackEvent.TOGGLE_OFF

    /** A wrong or missing key on a key-gated action rejects with the key sound; other denials stay messages. */
    private fun rejectIfWrongKey(outcome: Outcome<*>) {
        if (outcome is Outcome.Denied && FeedbackEvents.forDenial(outcome.reason) == FeedbackEvent.KEY_REJECTED) {
            feedback.play(FeedbackEvent.KEY_REJECTED)
        }
    }

    private fun <T> report(outcome: Outcome<T>, success: (T) -> String) {
        when (outcome) {
            is Outcome.Denied -> post(describe(outcome.reason, outcome.remainingMillis))
            is Outcome.NeedsConfirmation -> Unit
            is Outcome.Success -> {
                val base = success(outcome.value)
                val failed = outcome.failedPackages
                post(if (failed.isEmpty()) base else "$base. WARNING, could not change: ${failed.joinToString()}")
            }
        }
    }

    private fun post(message: String, canRetry: Boolean = false) =
        _ui.update { it.copy(message = message, canRetry = canRetry) }

    private fun guarded(busy: Busy = Busy.NONE, block: suspend () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            _ui.update { it.copy(busy = busy) }
            try {
                guardedSuspend(retry = { guarded(busy, block) }, block = block)
            } finally {
                _ui.update { it.copy(busy = Busy.NONE) }
            }
            reloadSnapshot()
        }
    }

    private suspend fun guardedSuspend(retry: (() -> Unit)? = null, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: EnforcerUnavailableException) {
            // Typed, direction-aware text from the connection layer; the lock state was not touched.
            retryAction = retry
            post(e.message ?: "Not available.", canRetry = retry != null)
            refreshAdb()
        } catch (e: Exception) {
            post("Error: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private companion object {
        const val REQUEST_SHIZUKU = 4711
        const val EARLY_UNLOCK_WINDOW = 60_000L
    }

    private fun left(remaining: Long?) = remaining?.let { ", ${StatsFormat.remaining(it)} left" } ?: ""

    private fun describe(r: Reason, remaining: Long? = null): String = when (r) {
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
        Reason.UNKNOWN_PROFILE -> "That profile no longer exists."
        Reason.INVALID_NAME -> "Give the profile a name."
        Reason.NAME_TAKEN -> "Another profile already has that name."
        Reason.LAST_PROFILE -> "You need at least one profile."
        Reason.UNLOCK_FAILED -> "Could not unlock: nothing changed. Still locked, try again."
        Reason.INVALID_SCHEDULE -> "Pick at least one day, and an end time different from the start."
        Reason.INVALID_DURATION -> "Pick a duration between 1 minute and 24 hours."
        Reason.TIMED_LOCK -> "This lock ends on its own${left(remaining)}. Only your card can end it early."
        Reason.STRICT_MODE -> "Strict mode is on${left(remaining)}. Emergency codes and pauses are off, your card still works."
        Reason.PAUSE_NOT_ALLOWED -> "This profile doesn't allow a pause."
        Reason.PAUSE_USED_TODAY -> "You already used today's pause. It resets at midnight."
        Reason.PAUSE_ACTIVE -> "A pause is already running."
        Reason.PAUSE_RESUME_FAILED -> "Could not lock the apps again. Retrying shortly."
        Reason.STRICT_ACTIVE -> "Strict mode is on${left(remaining)}. It can't be turned off early."
    }
}
