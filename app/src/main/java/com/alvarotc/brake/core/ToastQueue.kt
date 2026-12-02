package com.alvarotc.brake.core

/** A message waiting for, or taking, its turn in the toast host. [id] tells two equal messages apart. */
data class QueuedToast(val id: Long, val message: UiMessage)

/**
 * One toast at a time with a short line behind it. Immutable: every call returns the next state.
 * An identical text already showing or waiting is ignored, so a double tap does not stack twice.
 * When the line is full the oldest waiting message goes: a fresh one matters more than a stale one.
 */
data class ToastQueue(val current: QueuedToast? = null, val pending: List<QueuedToast> = emptyList()) {
    fun offer(id: Long, message: UiMessage): ToastQueue {
        val last = pending.lastOrNull() ?: current
        if (last?.message?.text == message.text) return this
        val toast = QueuedToast(id, message)
        if (current == null && pending.isEmpty()) return copy(current = toast)
        return copy(pending = (pending + toast).takeLast(MAX_PENDING))
    }

    /** The shown toast is gone (timed out, swiped, tapped, action pressed). The next one waits for [advance]. */
    fun dismiss(id: Long): ToastQueue = if (current?.id == id) copy(current = null) else this

    /** Brings the next waiting toast up, once the previous one has left the screen. */
    fun advance(): ToastQueue =
        if (current != null || pending.isEmpty()) this else copy(current = pending.first(), pending = pending.drop(1))

    companion object { const val MAX_PENDING = 3 }
}

/** Swipe to dismiss: past 40% of the toast size, or a quick flick faster than 0.11 px/ms. */
fun swipeDismisses(distancePx: Float, extentPx: Float, elapsedMs: Long): Boolean {
    val d = kotlin.math.abs(distancePx)
    if (extentPx > 0f && d >= extentPx * 0.4f) return true
    return elapsedMs > 0 && d / elapsedMs > 0.11f
}
