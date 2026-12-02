package com.alvarotc.brake.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ToastQueueTest {
    private fun UiText.raw() = (this as UiText.Raw).value

    private fun m(text: String) = UiMessage(uiRaw(text))

    @Test fun firstMessageShowsAtOnce() {
        val q = ToastQueue().offer(1, m("a"))
        assertEquals("a", q.current?.message?.text?.raw())
        assertTrue(q.pending.isEmpty())
    }

    @Test fun secondWaitsForTheFirst() {
        val q = ToastQueue().offer(1, m("a")).offer(2, m("b"))
        assertEquals("a", q.current?.message?.text?.raw())
        assertEquals(listOf("b"), q.pending.map { it.message.text.raw() })
    }

    @Test fun nextComesOnlyAfterTheCurrentLeft() {
        var q = ToastQueue().offer(1, m("a")).offer(2, m("b"))
        assertEquals("a", q.advance().current?.message?.text?.raw())
        q = q.dismiss(1)
        assertNull(q.current)
        q = q.advance()
        assertEquals("b", q.current?.message?.text?.raw())
        assertTrue(q.pending.isEmpty())
    }

    @Test fun sameTextTwiceInARowIsIgnored() {
        val q = ToastQueue().offer(1, m("a")).offer(2, m("a"))
        assertTrue(q.pending.isEmpty())
        val q2 = ToastQueue().offer(1, m("a")).offer(2, m("b")).offer(3, m("b"))
        assertEquals(1, q2.pending.size)
    }

    @Test fun sameTextAgainAfterItWentIsAllowed() {
        val q = ToastQueue().offer(1, m("a")).dismiss(1).offer(2, m("a"))
        assertEquals(2L, q.current?.id)
    }

    @Test fun lineIsShortAndDropsTheOldest() {
        var q = ToastQueue().offer(0, m("0"))
        for (i in 1..5) q = q.offer(i.toLong(), m("$i"))
        assertEquals(ToastQueue.MAX_PENDING, q.pending.size)
        assertEquals(listOf("3", "4", "5"), q.pending.map { it.message.text.raw() })
    }

    @Test fun dismissingAStaleIdChangesNothing() {
        val q = ToastQueue().offer(1, m("a"))
        assertEquals(q, q.dismiss(99))
    }

    @Test fun advanceWithNothingWaitingIsANoOp() {
        assertEquals(ToastQueue(), ToastQueue().advance())
    }

    // --- swipe ---

    @Test fun slowShortDragSpringsBack() {
        assertFalse(swipeDismisses(100f, 1000f, 1_000))
    }

    @Test fun farDragDismisses() {
        assertTrue(swipeDismisses(-400f, 1000f, 2_000))
        assertTrue(swipeDismisses(400f, 1000f, 2_000))
    }

    @Test fun quickFlickDismissesEvenWhenShort() {
        assertTrue(swipeDismisses(60f, 1000f, 100))
        assertFalse(swipeDismisses(10f, 1000f, 100))
    }

    @Test fun zeroElapsedDoesNotDivideByZero() {
        assertFalse(swipeDismisses(5f, 1000f, 0))
    }
}
