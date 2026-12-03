package com.alvarotc.brake.core

/** Things that happen in Brake that may deserve a sound or a vibration. Silent ones are listed on purpose. */
enum class FeedbackEvent {
    LOCK_WITH_KEY, LOCK_FROM_APP, UNLOCK_WITH_KEY, UNLOCK_FROM_APP,
    KEY_PAIRED, CONNECTION_ESTABLISHED, KEY_REJECTED,
    CODE_REJECTED, PAUSE_START, PAUSE_END, STRICT_ON, GUARD_BLOCKED, TOGGLE_ON, TOGGLE_OFF,
    SCHEDULED_LOCK, SCHEDULED_UNLOCK, CONNECTION_LOST, ERROR,
}

/** The five sounds. Only these moments make noise. */
enum class FeedbackSound { LOCK, UNLOCK, PAIR, CONNECT, REJECT }

/** Haptic primitives, named as in VibrationEffect.Composition. */
enum class HapticPrimitive { CLICK, THUD, QUICK_RISE, TICK, LOW_TICK }

/** The predefined effect used when the device cannot play every primitive of a pattern. */
enum class HapticFallback { CLICK, TICK, HEAVY_CLICK, DOUBLE_CLICK }

data class HapticStep(val primitive: HapticPrimitive, val scale: Float, val delayMillis: Int = 0)

data class HapticPattern(val steps: List<HapticStep>, val fallback: HapticFallback)

data class FeedbackCue(val sound: FeedbackSound? = null, val haptic: HapticPattern? = null) {
    val isSilent: Boolean get() = sound == null && haptic == null
}

/**
 * Plays a cue through two backends without ever throwing: sound and haptic fail independently
 * (missing permission, no vibrator, audio error) and only reach [onError]. Feedback must never break app logic.
 */
fun deliverSafely(
    cue: FeedbackCue,
    playSound: (FeedbackSound) -> Unit,
    vibrate: (HapticPattern) -> Unit,
    onError: (Throwable) -> Unit,
) {
    cue.sound?.let { runCatching { playSound(it) }.onFailure(onError) }
    cue.haptic?.let { runCatching { vibrate(it) }.onFailure(onError) }
}

/** What each event sounds and feels like. */
object FeedbackMap {
    private fun p(fallback: HapticFallback, vararg steps: HapticStep) = HapticPattern(steps.toList(), fallback)
    private fun s(primitive: HapticPrimitive, scale: Float, delay: Int = 0) = HapticStep(primitive, scale, delay)

    /** Same pattern as a rejected key, used for a rejected emergency code too. */
    val REJECT = p(HapticFallback.DOUBLE_CLICK, s(HapticPrimitive.LOW_TICK, 0.8f), s(HapticPrimitive.LOW_TICK, 0.6f, 80))

    fun cue(event: FeedbackEvent): FeedbackCue = when (event) {
        FeedbackEvent.LOCK_WITH_KEY -> FeedbackCue(
            FeedbackSound.LOCK,
            p(HapticFallback.HEAVY_CLICK, s(HapticPrimitive.CLICK, 1.0f), s(HapticPrimitive.THUD, 0.7f, 55)),
        )
        FeedbackEvent.LOCK_FROM_APP -> FeedbackCue(
            FeedbackSound.LOCK,
            p(HapticFallback.CLICK, s(HapticPrimitive.CLICK, 0.8f), s(HapticPrimitive.THUD, 0.5f, 55)),
        )
        FeedbackEvent.UNLOCK_WITH_KEY -> FeedbackCue(
            FeedbackSound.UNLOCK,
            p(HapticFallback.CLICK, s(HapticPrimitive.CLICK, 0.6f), s(HapticPrimitive.QUICK_RISE, 0.4f, 40)),
        )
        FeedbackEvent.UNLOCK_FROM_APP -> FeedbackCue(
            FeedbackSound.UNLOCK,
            p(HapticFallback.TICK, s(HapticPrimitive.CLICK, 0.5f), s(HapticPrimitive.QUICK_RISE, 0.3f, 40)),
        )
        FeedbackEvent.KEY_PAIRED -> FeedbackCue(
            FeedbackSound.PAIR,
            p(HapticFallback.CLICK, s(HapticPrimitive.TICK, 0.5f), s(HapticPrimitive.CLICK, 0.7f, 90)),
        )
        FeedbackEvent.CONNECTION_ESTABLISHED -> FeedbackCue(
            FeedbackSound.CONNECT,
            p(HapticFallback.CLICK, s(HapticPrimitive.CLICK, 0.6f)),
        )
        FeedbackEvent.KEY_REJECTED -> FeedbackCue(FeedbackSound.REJECT, REJECT)
        FeedbackEvent.CODE_REJECTED -> FeedbackCue(haptic = REJECT)
        FeedbackEvent.PAUSE_START -> FeedbackCue(haptic = p(HapticFallback.TICK, s(HapticPrimitive.QUICK_RISE, 0.35f)))
        FeedbackEvent.PAUSE_END -> FeedbackCue(haptic = p(HapticFallback.CLICK, s(HapticPrimitive.THUD, 0.5f)))
        FeedbackEvent.STRICT_ON -> FeedbackCue(haptic = p(HapticFallback.HEAVY_CLICK, s(HapticPrimitive.THUD, 1.0f)))
        FeedbackEvent.GUARD_BLOCKED -> FeedbackCue(
            haptic = p(HapticFallback.TICK, s(HapticPrimitive.LOW_TICK, 0.6f), s(HapticPrimitive.THUD, 0.4f, 50)),
        )
        // The spec uses the TOGGLE_ON/OFF view constants; without a view the closest primitive is a light tick.
        FeedbackEvent.TOGGLE_ON -> FeedbackCue(haptic = p(HapticFallback.TICK, s(HapticPrimitive.TICK, 0.6f)))
        FeedbackEvent.TOGGLE_OFF -> FeedbackCue(haptic = p(HapticFallback.TICK, s(HapticPrimitive.LOW_TICK, 0.5f)))
        FeedbackEvent.SCHEDULED_LOCK, FeedbackEvent.SCHEDULED_UNLOCK,
        FeedbackEvent.CONNECTION_LOST, FeedbackEvent.ERROR -> FeedbackCue()
    }
}

data class FeedbackSettings(val soundsEnabled: Boolean = true, val hapticsEnabled: Boolean = true)

/** Do Not Disturb as feedback sees it. */
enum class DndLevel { OFF, PRIORITY, ALARMS_ONLY, TOTAL_SILENCE }

/** What the phone is doing right now. */
data class FeedbackEnv(
    val settings: FeedbackSettings = FeedbackSettings(),
    val ringerNormal: Boolean = true,
    val dnd: DndLevel = DndLevel.OFF,
    /** The app has a visible activity. */
    val appVisible: Boolean = true,
    val screenOn: Boolean = true,
)

/** Applies the user's settings and the phone's state to a cue, and rate-limits the guard. */
class FeedbackPlanner(clock: () -> Long = System::currentTimeMillis) {
    private val guardCooldown = Cooldown(GUARD_INTERVAL_MILLIS, clock)

    fun plan(event: FeedbackEvent, env: FeedbackEnv): FeedbackCue {
        val cue = FeedbackMap.cue(event)
        val sound = cue.sound?.takeIf { soundAllowed(env) }
        var haptic = cue.haptic?.takeIf { hapticAllowed(env) }
        // Pause end only matters while the app is on screen: in the background the notice already says it.
        if (event == FeedbackEvent.PAUSE_END && !env.appVisible) haptic = null
        if (event == FeedbackEvent.GUARD_BLOCKED && haptic != null && !guardCooldown.tryAcquire("guard")) haptic = null
        return FeedbackCue(sound, haptic)
    }

    companion object {
        const val GUARD_INTERVAL_MILLIS = 5_000L

        /** A sound needs the setting, the ringer on, nothing stricter than priority-only DND, and the app in use. */
        fun soundAllowed(env: FeedbackEnv): Boolean = env.settings.soundsEnabled && env.ringerNormal &&
            env.dnd != DndLevel.ALARMS_ONLY && env.dnd != DndLevel.TOTAL_SILENCE && env.appVisible && env.screenOn

        /** Vibration only needs the setting and no total silence. */
        fun hapticAllowed(env: FeedbackEnv): Boolean = env.settings.hapticsEnabled && env.dnd != DndLevel.TOTAL_SILENCE
    }
}

object FeedbackEvents {
    /** A pause that was running has ended and the lock is still on. */
    fun pauseEnded(before: Snapshot, after: Snapshot): Boolean =
        before.pauseUntilMillis != null && after.pauseUntilMillis == null && after.state.isLocked

    /** The event for a card tap's outcome, or null when it stays silent (confirmation pending, generic failure). */
    fun forCardTap(outcome: Outcome<LockState>): FeedbackEvent? = when (outcome) {
        is Outcome.Success ->
            if (outcome.value == LockState.UNLOCKED) FeedbackEvent.UNLOCK_WITH_KEY else FeedbackEvent.LOCK_WITH_KEY
        is Outcome.Denied -> forDenial(outcome.reason)
        is Outcome.NeedsConfirmation -> null
    }

    /** A wrong or missing key rejects with sound; a wrong emergency code only vibrates; the rest is a plain message. */
    fun forDenial(reason: Reason): FeedbackEvent? = when (reason) {
        Reason.WRONG_CARD, Reason.NO_CARD -> FeedbackEvent.KEY_REJECTED
        Reason.WRONG_CODE -> FeedbackEvent.CODE_REJECTED
        else -> null
    }
}
