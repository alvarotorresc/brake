package com.alvarotc.brake

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import android.os.VibratorManager
import com.alvarotc.brake.core.DndLevel
import com.alvarotc.brake.core.FeedbackCue
import com.alvarotc.brake.core.FeedbackEnv
import com.alvarotc.brake.core.FeedbackEvent
import com.alvarotc.brake.core.FeedbackPlanner
import com.alvarotc.brake.core.FeedbackSettings
import com.alvarotc.brake.core.FeedbackSound
import com.alvarotc.brake.core.HapticFallback
import com.alvarotc.brake.core.HapticPattern
import com.alvarotc.brake.core.HapticPrimitive
import com.alvarotc.brake.core.deliverSafely
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/**
 * The one place that plays sound and vibration: callers say what happened, the planner decides what is allowed
 * (settings, ringer, Do Not Disturb, app on screen, guard rate limit) and this class plays it.
 * Samples live in SoundPool, loaded at start; each new sound stops the previous one so they never overlap.
 */
class Feedback(
    context: Context,
    private val store: FeedbackSettingsStore,
    private val visibility: AppVisibility,
) {
    private val app = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val planner = FeedbackPlanner()

    private val _settings = MutableStateFlow(FeedbackSettings())
    val settings: StateFlow<FeedbackSettings> = _settings

    private val vibrator: Vibrator? = app.getSystemService(VibratorManager::class.java)?.defaultVibrator
    private val audio = app.getSystemService(AudioManager::class.java)
    private val notifications = app.getSystemService(NotificationManager::class.java)
    private val power = app.getSystemService(PowerManager::class.java)

    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(2)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val sampleIds: Map<FeedbackSound, Int> = mapOf(
        FeedbackSound.LOCK to R.raw.fb_lock,
        FeedbackSound.UNLOCK to R.raw.fb_unlock,
        FeedbackSound.PAIR to R.raw.fb_pair,
        FeedbackSound.CONNECT to R.raw.fb_connect,
        FeedbackSound.REJECT to R.raw.fb_reject,
    ).mapValues { (_, res) -> pool.load(app, res, 1) }
    @Volatile private var lastStream = 0

    init {
        scope.launch { store.settings.catch { }.collect { _settings.value = it } }
    }

    /** Plays what [event] calls for, if the settings and the phone's state allow it. Safe from any thread. */
    fun play(event: FeedbackEvent) = deliver(planner.plan(event, env()))

    /** Switch just turned on: plays its sample, whatever the other switch says. */
    fun setSounds(enabled: Boolean) {
        _settings.value = _settings.value.copy(soundsEnabled = enabled)
        scope.launch { store.setSounds(enabled) }
        if (enabled) {
            val cue = planner.plan(FeedbackEvent.LOCK_FROM_APP, env().copy(settings = FeedbackSettings(true, false)))
            deliver(cue)
        }
    }

    fun setHaptics(enabled: Boolean) {
        _settings.value = _settings.value.copy(hapticsEnabled = enabled)
        scope.launch { store.setHaptics(enabled) }
        if (enabled) {
            val cue = planner.plan(FeedbackEvent.LOCK_WITH_KEY, env().copy(settings = FeedbackSettings(false, true)))
            deliver(cue)
        }
    }

    private fun env() = FeedbackEnv(
        settings = _settings.value,
        ringerNormal = audio?.ringerMode == AudioManager.RINGER_MODE_NORMAL,
        dnd = dndLevel(),
        appVisible = visibility.isVisible,
        screenOn = power?.isInteractive != false,
    )

    private fun dndLevel(): DndLevel = when (notifications?.currentInterruptionFilter) {
        NotificationManager.INTERRUPTION_FILTER_PRIORITY -> DndLevel.PRIORITY
        NotificationManager.INTERRUPTION_FILTER_ALARMS -> DndLevel.ALARMS_ONLY
        NotificationManager.INTERRUPTION_FILTER_NONE -> DndLevel.TOTAL_SILENCE
        else -> DndLevel.OFF
    }

    private fun deliver(cue: FeedbackCue) {
        deliverSafely(cue, ::playSound, ::vibrate) { Log.w("Brake", "feedback failed: ${it::class.java.name}") }
    }

    private fun playSound(sound: FeedbackSound) {
        val id = sampleIds[sound] ?: return
        if (lastStream != 0) pool.stop(lastStream)
        // Returns 0 when the sample is not loaded yet; nothing to do then.
        lastStream = pool.play(id, 1f, 1f, 1, 0, 1f)
    }

    private fun vibrate(pattern: HapticPattern) {
        val vib = vibrator?.takeIf { it.hasVibrator() } ?: return
        val primitives = pattern.steps.map { it.primitive.toPlatform() }.toIntArray()
        val effect = if (vib.areAllPrimitivesSupported(*primitives)) {
            VibrationEffect.startComposition().also { c ->
                pattern.steps.forEach { c.addPrimitive(it.primitive.toPlatform(), it.scale, it.delayMillis) }
            }.compose()
        } else {
            VibrationEffect.createPredefined(pattern.fallback.toPlatform())
        }
        // USAGE_TOUCH follows the system "touch feedback" vibration setting.
        vib.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
    }

    private fun HapticPrimitive.toPlatform(): Int = when (this) {
        HapticPrimitive.CLICK -> VibrationEffect.Composition.PRIMITIVE_CLICK
        HapticPrimitive.THUD -> VibrationEffect.Composition.PRIMITIVE_THUD
        HapticPrimitive.QUICK_RISE -> VibrationEffect.Composition.PRIMITIVE_QUICK_RISE
        HapticPrimitive.TICK -> VibrationEffect.Composition.PRIMITIVE_TICK
        HapticPrimitive.LOW_TICK -> VibrationEffect.Composition.PRIMITIVE_LOW_TICK
    }

    private fun HapticFallback.toPlatform(): Int = when (this) {
        HapticFallback.CLICK -> VibrationEffect.EFFECT_CLICK
        HapticFallback.TICK -> VibrationEffect.EFFECT_TICK
        HapticFallback.HEAVY_CLICK -> VibrationEffect.EFFECT_HEAVY_CLICK
        HapticFallback.DOUBLE_CLICK -> VibrationEffect.EFFECT_DOUBLE_CLICK
    }
}
