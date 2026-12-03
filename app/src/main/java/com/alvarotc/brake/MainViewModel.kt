package com.alvarotc.brake

import android.app.Application
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.alvarotc.brake.core.AdbOutcome
import com.alvarotc.brake.core.BlockingError
import com.alvarotc.brake.core.Done
import com.alvarotc.brake.core.ErrorScope
import com.alvarotc.brake.core.MessageAction
import com.alvarotc.brake.core.Messages
import com.alvarotc.brake.core.Notice
import com.alvarotc.brake.core.ProfileRules
import com.alvarotc.brake.core.UiMessage
import com.alvarotc.brake.core.UiText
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
import com.alvarotc.brake.core.Schedule
import com.alvarotc.brake.core.Section
import com.alvarotc.brake.core.SecretHasher
import com.alvarotc.brake.core.Snapshot
import com.alvarotc.brake.core.TapGate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import rikka.shizuku.Shizuku
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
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
    /** A problem that asks for a decision. Drawn inline in its screen until resolved; never a floating message. */
    val blockingError: BlockingError? = null,
    /** Settings, Protection: what to do next after the device owner was removed. Gone when Settings is left. */
    val protectionNote: UiText? = null,
    /** Error under the emergency code field. */
    val codeError: UiText? = null,
    val loaded: Boolean = false,
    val mode: Mode = Mode.SHIZUKU_NOT_INSTALLED,
    val nfcAvailable: Boolean = true,
    val nfcEnabled: Boolean = true,
    val snapshot: Snapshot = Snapshot(),
    val apps: List<AppEntry> = emptyList(),
    val pending: Pending = Pending.NONE,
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
    /** The first-run tutorial has been shown. Null until the stored flag is read. */
    val tutorialSeen: Boolean? = null,
    /** The first app scan finished, so an empty list means no apps and not "still loading". */
    val appsLoaded: Boolean = false,
    /** A key was just paired: the pair sheet shows its success moment before the codes sheet takes over. */
    val pairDone: Boolean = false,
) {
    /** Emergency codes the user has not confirmed saving yet: stored, so they survive a restart. */
    val newCodes: List<String>?
        get() = snapshot.unconfirmedCodes.takeIf { it.isNotEmpty() }

    /** Profile the app button would lock right now. */
    val selectedProfile: Profile
        get() = selectedProfileId?.let(snapshot::profile) ?: snapshot.defaultProfile
}

/** A key was paired: waiting ends at once (a second tap can no longer write), the success moment is a separate flag. */
internal fun UiState.pairingSucceeded(snapshot: Snapshot): UiState =
    copy(snapshot = snapshot, pending = Pending.NONE, pairDone = true)

/** The success moment is over. The codes stay in the snapshot until confirmed. */
internal fun UiState.pairingFinished(): UiState = copy(pairDone = false)

private const val TAG = "Brake"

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

    /** "Replay tutorial" in Help: the stored flag goes back to false, so whoever shows the tutorial shows it again. */
    fun replayTutorial() {
        viewModelScope.launch { app.tutorial.setSeen(false) }
    }

    /** One-shot messages for the toast host. Unlike state they do not come back after a rotation. */
    private val _messages = Channel<UiMessage>(Channel.BUFFERED)
    val messages: Flow<UiMessage> = _messages.receiveAsFlow()

    private val shizukuListener = object : Shizuku.OnBinderReceivedListener, Shizuku.OnBinderDeadListener,
        Shizuku.OnRequestPermissionResultListener {
        override fun onBinderReceived() = refresh()
        override fun onBinderDead() = refresh()
        override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) = refresh(reapply = true)
    }

    init {
        Log.d(TAG, "MainViewModel init id=${System.identityHashCode(this)}")
        viewModelScope.launch { app.tutorial.tutorialSeen.collect { seen -> _ui.update { it.copy(tutorialSeen = seen) } } }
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
            emit(Messages.shizukuPermission(e.message))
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
            var policyError: Notice? = null
            if (mode.ready) {
                try {
                    if (mode == Mode.DEVICE_OWNER) app.deviceOwner.protectSelf()
                    // Own ADB connects on demand (a lock/unlock or "Connect now"), never just for opening the app.
                    if (reapply && mode != Mode.OWN_ADB) controller.reapply()
                } catch (e: Exception) {
                    retryAction = { refresh(reapply = true) }
                    policyError = Messages.policiesFailed(e.message)
                }
            }
            // Timed locks that came due while the app was closed end now, and the alarm is armed again.
            // Side effects never abort the refresh: the list and snapshot below must always be published.
            if (mode.ready) runCatching { app.lockAlarms.tickAndRearm() }
            runCatching { GuardEnabler.ensure(app) }
            _ui.update { it.copy(guardOn = runCatching { GuardEnabler.isEnabled(app) }.getOrDefault(false)) }
            val apps = AppRepository.blockableApps(app)
            val snap = controller.snapshot()
            // Catches up with changes made while the app was away (access granted, notification allowed).
            runCatching { app.effects.sync(snap) }
            _ui.update { it.copy(snapshot = snap, apps = apps, appsLoaded = true) }
            policyError?.let(::emit)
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
            if (outcome == AdbOutcome.Connected) {
                feedback.play(FeedbackEvent.CONNECTION_ESTABLISHED)
                clearBlocking(ErrorScope.CONNECTION)
                emit(Messages.success(Done.CONNECTED))
            } else {
                retryAction = ::connectAdbNow
                emit(Messages.connectionFailed(outcome.describe(unlocking = true)))
            }
        }
    }

    /** Pairing finished: pick the new mode and clear stale errors. */
    fun onPaired() {
        refresh()
        _ui.update { it.copy(blockingError = null) }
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

    /** Repeats the request that failed. Set only where a notice with a retry is emitted, so a stale one never replays. */
    private var retryAction: (() -> Unit)? = null

    /** The last [guarded] request, a candidate for [retryAction] if it ends in a retryable notice. */
    private var lastGuardRetry: (() -> Unit)? = null

    fun retry() {
        val action = retryAction ?: return
        _ui.update { it.copy(blockingError = null) }
        action()
    }

    /** The toast action was pressed. */
    fun onMessageAction(action: MessageAction) = when (action) {
        MessageAction.UNDO -> undoDeleteProfile()
        MessageAction.TRY_AGAIN -> retry()
        MessageAction.PAIR_CARD -> setPending(Pending.PAIR)
    }

    /** The tutorial was finished or skipped. It stays gone until Settings, Help, Replay tutorial sets the flag back. */
    fun markTutorialSeen() {
        _ui.update { it.copy(tutorialSeen = true) }
        viewModelScope.launch { app.tutorial.setSeen(true) }
    }

    fun clearCodeError() = _ui.update { it.copy(codeError = null) }

    /** Leaving Settings: the note about the removed device owner has been seen. */
    fun clearProtectionNote() = _ui.update { it.copy(protectionNote = null) }

    /** "I've saved them": the plaintext codes are dropped for good. */
    fun dismissCodes() {
        Log.d(TAG, "codes confirmed")
        _ui.update { it.copy(snapshot = it.snapshot.copy(unconfirmedCodes = emptyList())) }
        viewModelScope.launch(Dispatchers.IO) {
            controller.confirmCodes()
            reloadSnapshot()
        }
    }

    fun setPending(p: Pending) {
        Log.d(TAG, "setPending $p (was ${_ui.value.pending}, pairDone=${_ui.value.pairDone}) vm=${System.identityHashCode(this)}")
        _ui.update { it.copy(pending = p, blockingError = null) }
    }

    fun selectProfile(id: String) = _ui.update { it.copy(selectedProfileId = id) }

    fun selectDuration(millis: Long?) = _ui.update { it.copy(selectedDurationMillis = millis) }

    fun toggleApp(profileId: String, pkg: String, checked: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = controller.snapshot().profile(profileId)?.apps ?: emptySet()
            val next = if (checked) current + pkg else current - pkg
            report(controller.setProfileApps(profileId, next)) { Done.LIST_UPDATED }
            reloadSnapshot()
        }
    }

    fun setProfileSections(id: String, sections: Set<Section>) = guarded {
        saved(controller.setProfileSections(id, sections), Done.SECTIONS_UPDATED)
    }

    fun setProfileDomains(id: String, domains: Set<String>) = guarded {
        saved(controller.setProfileDomains(id, domains), Done.WEBSITES_UPDATED)
    }

    fun setAlwaysSections(sections: Set<Section>) = guarded {
        saved(controller.setAlwaysSections(sections), Done.SECTIONS_UPDATED)
    }

    fun setAlwaysDomains(domains: Set<String>) = guarded {
        saved(controller.setAlwaysDomains(domains), Done.WEBSITES_UPDATED)
    }

    /** After a sections or websites change is saved, makes sure the service that enforces it is on. */
    private suspend fun saved(outcome: Outcome<Unit>, done: Done) {
        report(outcome) { done }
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
        report(r) { Done.PROFILE_CREATED }
        if (r is Outcome.Success) _ui.update { it.copy(selectedProfileId = r.value) }
    }

    fun renameProfile(id: String, name: String) = guarded {
        report(controller.renameProfile(id, name)) { Done.PROFILE_RENAMED }
    }

    // The profile just deleted waits here, in memory only, for as long as its Undo toast is on screen.
    private var lastDeleted: ProfileRules.Deleted? = null
    private var undoExpiry: Job? = null

    fun deleteProfile(id: String) = guarded {
        val before = controller.deletedProfile(id)
        val r = controller.deleteProfile(id)
        report(r) { Done.PROFILE_DELETED }
        if (r is Outcome.Success && before != null) {
            lastDeleted = before
            undoExpiry?.cancel()
            undoExpiry = viewModelScope.launch {
                delay(UNDO_WINDOW)
                lastDeleted = null
            }
        }
    }

    /** A toast left the screen (or was never shown): an Undo that is gone cannot be pressed any more. */
    fun onToastGone(message: UiMessage) {
        if (message.action == MessageAction.UNDO) {
            lastDeleted = null
            undoExpiry?.cancel()
        }
    }

    /** "Undo" on the Profile deleted toast. Does nothing once the toast is gone. */
    fun undoDeleteProfile() {
        val deleted = lastDeleted ?: return
        lastDeleted = null
        undoExpiry?.cancel()
        guarded { report(controller.restoreProfile(deleted)) { Done.PROFILE_RESTORED } }
    }

    fun setDefaultProfile(id: String) = guarded {
        val name = controller.snapshot().profile(id)?.name
        report(controller.setDefaultProfile(id), name = name) { Done.DEFAULT_PROFILE_SET }
    }

    fun lockFromApp() = guarded(Busy.LOCKING) {
        val duration = _ui.value.selectedDurationMillis
        val r = controller.lockFromApp(_ui.value.selectedProfile.id, duration)
        if (r is Outcome.Success) feedback.play(FeedbackEvent.LOCK_FROM_APP)
        report(r) { Done.LOCKED }
    }

    fun startPause() = guarded(onHome = true) {
        val r = controller.startPause()
        if (r is Outcome.Success) feedback.play(FeedbackEvent.PAUSE_START)
        report(r) { Done.PAUSE_STARTED }
    }

    fun setPauseAllowed(id: String, allowed: Boolean) = guarded {
        val r = controller.setPauseAllowed(id, allowed)
        if (r is Outcome.Success) feedback.play(toggle(allowed))
        report(r) { if (allowed) Done.PAUSE_ALLOWED else Done.PAUSE_OFF }
    }

    fun setStrict(durationMillis: Long) = guarded {
        val r = controller.setStrict(durationMillis)
        if (r is Outcome.Success) feedback.play(FeedbackEvent.STRICT_ON)
        report(r, durationMillis = durationMillis) { Done.STRICT_SET }
    }

    fun setProfileSchedule(id: String, schedule: Schedule?) = guarded {
        report(controller.setProfileSchedule(id, schedule)) { if (schedule == null) Done.SCHEDULE_REMOVED else Done.SCHEDULE_SAVED }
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
                guardedSuspend(onHome = true) {
                    val r = controller.confirmEarlyUnlock(secret)
                    FeedbackEvents.forCardTap(r)?.let(feedback::play)
                    report(r) { Done.UNLOCKED }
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
        report(r) { Done.UNLOCKED }
    }

    /** [onResult] gets true when the code was accepted, so the sheet that asked can close; a wrong code keeps it open. */
    fun unlockWithCode(code: String, onResult: (Boolean) -> Unit = {}) =
        guarded(if (_ui.value.snapshot.state.isLocked) Busy.UNLOCKING else Busy.NONE) {
            val wasLocked = _ui.value.snapshot.state.isLocked
            val r = controller.unlockWithCode(code)
            when {
                r is Outcome.Success && wasLocked -> feedback.play(FeedbackEvent.UNLOCK_FROM_APP)
                r is Outcome.Denied -> FeedbackEvents.forDenial(r.reason)?.let(feedback::play)
            }
            if (r is Outcome.Success) _ui.update { it.copy(codeError = null) }
            report(r) { Done.CODE_ACCEPTED }
            withContext(Dispatchers.Main) { onResult(r is Outcome.Success) }
        }

    fun setHardening(enabled: Boolean) = guarded {
        val r = controller.setHardening(enabled)
        if (r is Outcome.Success) feedback.play(toggle(enabled))
        report(r) { if (enabled) Done.HARDENING_ON else Done.HARDENING_OFF }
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
        if (!tapGate.tryStart()) {
            Log.d(TAG, "onTag ignored by tap gate")
            return
        }
        Log.d(TAG, "onTag pending=${_ui.value.pending} pairDone=${_ui.value.pairDone} prefetched=${prefetchedSecret != null}")
        lastGuardRetry = null
        viewModelScope.launch(Dispatchers.IO) {
            try { guardedSuspend(onHome = true) {
                val pending = _ui.value.pending
                if (pending == Pending.PAIR) {
                    pair(tag)
                } else {
                    val secret = prefetchedSecret ?: withContext(Dispatchers.IO) { NfcCodec.read(tag) }
                    if (secret == null) {
                        feedback.play(FeedbackEvent.KEY_REJECTED)
                        emit(Messages.notBrakeCard)
                    } else {
                        handleSecret(pending, secret)
                    }
                }
            } } finally { tapGate.finish() }
        }
    }

    private suspend fun handleSecret(pending: Pending, secret: ByteArray) {
        Log.d(TAG, "handleSecret pending=$pending")
        when (pending) {
            Pending.NONE -> {
                _ui.update { it.copy(busy = busyFor(it.snapshot.state.isLocked)) }
                val r = try { controller.tapCard(secret) } finally { _ui.update { it.copy(busy = Busy.NONE) } }
                FeedbackEvents.forCardTap(r)?.let(feedback::play)
                if (r is Outcome.NeedsConfirmation) askEarlyUnlock(secret, r)
                else report(r) { if (it == LockState.UNLOCKED) Done.UNLOCKED else Done.LOCKED }
            }
            Pending.REGENERATE -> {
                val r = controller.regenerateCodes(secret)
                rejectIfWrongKey(r)
                report(r) { Done.CODES_REGENERATED }
                // The new codes are persisted by the controller; the snapshot reload below brings them up.
                if (r is Outcome.Success) _ui.update { it.copy(pending = Pending.NONE) }
            }
            Pending.REMOVE_OWNER -> {
                val r = controller.removeDeviceOwner(secret)
                rejectIfWrongKey(r)
                report(r) { Done.OWNER_REMOVED }
                if (r is Outcome.Success) {
                    _ui.update { it.copy(pending = Pending.NONE) }
                    refresh()
                }
            }
            Pending.AUTHORIZE_REPAIR -> {
                val r = controller.authorizeRepair(secret)
                rejectIfWrongKey(r)
                if (r is Outcome.Success) {
                    _ui.update { it.copy(pending = Pending.PAIR) }
                } else {
                    report(r) { Done.CARD_ACCEPTED }
                }
            }
            Pending.PAIR -> Unit
        }
        Log.d(TAG, "handleSecret done, pending now ${_ui.value.pending}")
        reloadSnapshot()
    }

    /** The success moment is over: the codes sheet (driven by the stored codes) takes over. */
    private fun finishPairing() {
        Log.d(TAG, "finishPairing")
        _ui.update { it.pairingFinished() }
    }

    private suspend fun pair(tag: Tag) {
        Log.d(TAG, "pair start pairDone=${_ui.value.pairDone}")
        // A second tap during the success moment must not write a different secret to another tag.
        if (_ui.value.pairDone) return
        // Never write a new secret to a tag unless pairing is allowed: a refused pairing would leave a dead key.
        val allowed = controller.canPair()
        Log.d(TAG, "canPair=${(allowed as? Outcome.Denied)?.reason ?: "OK"}")
        if (allowed is Outcome.Denied) {
            report(allowed) { Done.CARD_PAIRED }
            _ui.update { it.copy(pending = Pending.NONE) }
            return
        }
        val secret = SecretHasher.randomBytes(NfcCodec.SECRET_SIZE)
        val written = withContext(Dispatchers.IO) { NfcCodec.write(tag, secret) }
        Log.d(TAG, "write result=$written")
        if (written != NfcCodec.WriteResult.OK) {
            emit(Messages.cannotWrite(written))
            return
        }
        val r = controller.pairCard(secret)
        Log.d(TAG, "pairCard outcome=${r::class.simpleName} reason=${(r as? Outcome.Denied)?.reason}")
        if (r is Outcome.Success) {
            // State first, then the extras: a failure in feedback must never leave the sheet waiting without codes.
            _ui.update { it.pairingSucceeded(controller.snapshot()) }
            Log.d(TAG, "pairing succeeded, codes pending confirmation=${_ui.value.newCodes?.size ?: 0}")
            feedback.play(FeedbackEvent.KEY_PAIRED)
            viewModelScope.launch {
                delay(PAIR_SUCCESS_HOLD_MILLIS)
                finishPairing()
            }
        }
        report(r) { Done.CARD_PAIRED }
        reloadSnapshot()
    }

    private fun toggle(on: Boolean) = if (on) FeedbackEvent.TOGGLE_ON else FeedbackEvent.TOGGLE_OFF

    /** A wrong or missing key on a key-gated action rejects with the key sound; other denials stay messages. */
    private fun rejectIfWrongKey(outcome: Outcome<*>) {
        if (outcome is Outcome.Denied && FeedbackEvents.forDenial(outcome.reason) == FeedbackEvent.KEY_REJECTED) {
            feedback.play(FeedbackEvent.KEY_REJECTED)
        }
    }

    /** A toast raised by the UI itself (for example "Version copied"). */
    fun showMessage(message: UiMessage) {
        _messages.trySend(message)
    }

    /** Shows [notice] where it belongs: a toast event, or state for the inline blocks. */
    private fun emit(notice: Notice) {
        when (notice) {
            is Notice.Toast -> _messages.trySend(notice.message)
            is Notice.Blocking -> _ui.update { it.copy(blockingError = notice.error) }
            is Notice.ProtectionNote -> _ui.update { it.copy(protectionNote = notice.text) }
            is Notice.CodeError -> _ui.update { it.copy(codeError = notice.text) }
            Notice.Silent -> Unit
        }
    }

    private fun clearBlocking(scope: ErrorScope) =
        _ui.update { if (it.blockingError?.scope == scope) it.copy(blockingError = null) else it }

    /** Success maps to [Done] (most say nothing: the change is on screen); a refusal to its [Messages.denied] notice. */
    private fun <T> report(
        outcome: Outcome<T>, name: String? = null, durationMillis: Long? = null, done: (T) -> Done,
    ) {
        when (outcome) {
            is Outcome.Denied -> {
                val notice = Messages.denied(outcome.reason, outcome.remainingMillis, canRetry = lastGuardRetry != null)
                if (notice is Notice.Blocking && notice.error.retry) retryAction = lastGuardRetry
                emit(notice)
            }
            is Outcome.NeedsConfirmation -> Unit
            is Outcome.Success -> {
                // Apps that could not be changed stay listed on Home (failedPackages): no toast for them.
                _ui.update { it.copy(blockingError = it.blockingError?.takeIf { e -> e.scope == ErrorScope.CONNECTION }) }
                emit(Messages.success(done(outcome.value), name, durationMillis))
            }
        }
    }

    /** [onHome]: a failed connection is drawn in Home; defaults to the actions that show the busy ring. */
    private fun guarded(busy: Busy = Busy.NONE, onHome: Boolean = busy != Busy.NONE, block: suspend () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            _ui.update { it.copy(busy = busy) }
            val retry: () -> Unit = { guarded(busy, onHome, block) }
            lastGuardRetry = retry
            try {
                guardedSuspend(retry = retry, onHome = onHome, block = block)
            } finally {
                _ui.update { it.copy(busy = Busy.NONE) }
            }
            reloadSnapshot()
        }
    }

    private suspend fun guardedSuspend(retry: (() -> Unit)? = null, onHome: Boolean = false, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: EnforcerUnavailableException) {
            // Typed, direction-aware text from the connection layer; the lock state was not touched.
            retryAction = retry
            emit(Messages.unavailable(e.text, canRetry = retry != null, onHome = onHome))
            refreshAdb()
        } catch (e: Exception) {
            Log.e(TAG, "guardedSuspend failed: ${e::class.java.name}")
            retryAction = retry
            emit(Messages.failure(canRetry = retry != null))
        }
    }

    private companion object {
        const val REQUEST_SHIZUKU = 4711
        const val EARLY_UNLOCK_WINDOW = 60_000L
        /** How long the pair sheet holds its success moment before it closes. */
        const val PAIR_SUCCESS_HOLD_MILLIS = 450L
        /** Safety cap: the toast normally decides, this only frees the profile if the toast never shows. */
        const val UNDO_WINDOW = 60_000L
    }
}
