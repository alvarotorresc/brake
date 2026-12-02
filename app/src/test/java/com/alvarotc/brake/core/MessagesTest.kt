package com.alvarotc.brake.core

import com.alvarotc.brake.i18n.en
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MessagesTest {
    private fun toast(n: Notice) = (n as Notice.Toast).message

    // --- which success emits which kind ---

    @Test fun visibleChangesSaySomethingOnlyOnScreen() {
        val silent = listOf(
            Done.LIST_UPDATED, Done.SECTIONS_UPDATED, Done.WEBSITES_UPDATED, Done.PROFILE_CREATED, Done.PROFILE_RENAMED,
            Done.PROFILE_RESTORED, Done.LOCKED, Done.UNLOCKED, Done.PAUSE_STARTED, Done.PAUSE_ALLOWED, Done.PAUSE_OFF,
            Done.HARDENING_ON, Done.HARDENING_OFF, Done.CODES_REGENERATED, Done.CARD_PAIRED, Done.CARD_ACCEPTED, Done.CONNECTED,
        )
        silent.forEach { assertEquals("$it", Notice.Silent, Messages.success(it)) }
    }

    @Test fun everyDoneIsClassified() {
        val toasts = setOf(Done.PROFILE_DELETED, Done.DEFAULT_PROFILE_SET, Done.STRICT_SET, Done.SCHEDULE_SAVED, Done.SCHEDULE_REMOVED, Done.CODE_ACCEPTED)
        Done.entries.forEach {
            val n = Messages.success(it, name = "Work", durationMillis = 7_200_000L)
            when (it) {
                in toasts -> assertTrue("$it", n is Notice.Toast)
                Done.OWNER_REMOVED -> assertTrue(n is Notice.ProtectionNote)
                else -> assertEquals("$it", Notice.Silent, n)
            }
        }
    }

    @Test fun deletedProfileOffersUndoForSixSeconds() {
        val m = toast(Messages.success(Done.PROFILE_DELETED))
        assertEquals("Profile deleted", m.text.en())
        assertEquals(MessageAction.UNDO, m.action)
        assertEquals(6_000L, m.baseDurationMillis)
    }

    @Test fun codeAcceptedOffersToPairACard() {
        val m = toast(Messages.success(Done.CODE_ACCEPTED))
        assertEquals(MessageAction.PAIR_CARD, m.action)
        assertEquals(6_000L, m.baseDurationMillis)
    }

    @Test fun confirmationsWithoutActionLastFourSeconds() {
        assertEquals(4_000L, toast(Messages.success(Done.SCHEDULE_SAVED)).baseDurationMillis)
        assertEquals(4_000L, toast(Messages.success(Done.STRICT_SET, durationMillis = 7_200_000L)).baseDurationMillis)
        assertEquals("Strict mode is on for 2h 00m", toast(Messages.success(Done.STRICT_SET, durationMillis = 7_200_000L)).text.en())
    }

    @Test fun defaultProfileToastNamesTheProfile() {
        assertEquals("The key now locks Trabajo.", toast(Messages.success(Done.DEFAULT_PROFILE_SET, name = "Trabajo")).text.en())
    }

    @Test fun removedOwnerBecomesAnInlineNote() {
        assertTrue(Messages.success(Done.OWNER_REMOVED) is Notice.ProtectionNote)
    }

    // --- refusals ---

    @Test fun wrongCodeIsAFieldError() {
        assertEquals("Invalid or already used code.", (Messages.denied(Reason.WRONG_CODE) as Notice.CodeError).text.en())
    }

    @Test fun failedUnlockAndFailedResumeStayInline() {
        val unlock = (Messages.denied(Reason.UNLOCK_FAILED, canRetry = true) as Notice.Blocking).error
        assertEquals(ErrorScope.HOME, unlock.scope)
        assertTrue(unlock.retry)
        val resume = Messages.denied(Reason.PAUSE_RESUME_FAILED) as Notice.Blocking
        assertEquals(false, resume.error.retry)
    }

    @Test fun keyErrorsAreErrorToastsOfSixSeconds() {
        listOf(Reason.WRONG_CARD, Reason.INVALID_SECRET).forEach {
            val m = toast(Messages.denied(it))
            assertEquals(MessageKind.ERROR, m.kind)
            assertEquals(6_000L, m.baseDurationMillis)
        }
    }

    @Test fun everyReasonHasATreatment() {
        Reason.entries.forEach { assertTrue("$it", Messages.denied(it, 60_000L) !is Notice.Silent) }
    }

    @Test fun timedLockTextCarriesTheTimeLeft() {
        assertEquals("This lock ends on its own, 1h 00m left. Only your key can end it early.", toast(Messages.denied(Reason.TIMED_LOCK, 3_600_000L)).text.en())
    }

    @Test fun connectionDownIsInlineOnHomeAndAToastElsewhere() {
        assertTrue(Messages.unavailable(uiRaw("No Wi-Fi"), canRetry = true, onHome = true) is Notice.Blocking)
        val m = toast(Messages.unavailable(uiRaw("No Wi-Fi"), canRetry = true, onHome = false))
        assertEquals(MessageAction.TRY_AGAIN, m.action)
        assertNull(toast(Messages.unavailable(uiRaw("No Wi-Fi"), canRetry = false, onHome = false)).action)
    }

    @Test fun unexpectedFailureHidesTheException() {
        val m = toast(Messages.failure(canRetry = true))
        assertEquals("Something went wrong. Nothing changed.", m.text.en())
        assertEquals(MessageKind.ERROR, m.kind)
        assertEquals(MessageAction.TRY_AGAIN, m.action)
    }

    @Test fun policyFailureGoesUnderConnection() {
        val e = (Messages.policiesFailed("boom") as Notice.Blocking).error
        assertEquals(ErrorScope.CONNECTION, e.scope)
        assertEquals("boom", e.body.en())
    }

    @Test fun fieldErrorsReadTheSameAsTheirToasts() {
        assertEquals("Give the profile a name.", Messages.reasonText(Reason.INVALID_NAME).en())
        assertEquals("Another profile already has that name.", Messages.reasonText(Reason.NAME_TAKEN).en())
        assertEquals("Invalid or already used code.", Messages.reasonText(Reason.WRONG_CODE).en())
    }

    // --- duration ---

    @Test fun accessibilityCanOnlyLengthenAToast() {
        val m = UiMessage(uiRaw("x"))
        assertEquals(4_000L, toastDurationMillis(m) { it })
        assertEquals(10_000L, toastDurationMillis(m) { 10_000 })
        assertEquals(4_000L, toastDurationMillis(m) { 1_000 })
    }

    @Test fun actionAndErrorGetSixSeconds() {
        assertEquals(6_000L, UiMessage(uiRaw("x"), action = MessageAction.UNDO).baseDurationMillis)
        assertEquals(6_000L, UiMessage(uiRaw("x"), kind = MessageKind.ERROR).baseDurationMillis)
    }
}
