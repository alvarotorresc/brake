package com.alvarotc.brake.ui

import com.alvarotc.brake.Busy
import com.alvarotc.brake.core.LockState
import com.alvarotc.brake.ui.screens.CaptionKind
import com.alvarotc.brake.ui.screens.captionKind
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeCaptionTest {
    private fun kind(
        state: LockState = LockState.UNLOCKED, busy: Busy = Busy.NONE, nfcAvailable: Boolean = true, nfcEnabled: Boolean = true,
        hasCard: Boolean = true, paused: Boolean = false, msLeft: Long? = null,
    ) = captionKind(state, busy, nfcAvailable, nfcEnabled, hasCard, paused, msLeft)

    @Test fun readyWhenACardCanBeTapped() = assertEquals(CaptionKind.Ready, kind())

    @Test fun noCardAsksToPair() = assertEquals(CaptionKind.NoCard, kind(hasCard = false))

    @Test fun nfcOffComesBeforeNoCard() = assertEquals(CaptionKind.NfcOff, kind(nfcEnabled = false, hasCard = false))

    @Test fun noNfcChipHasNoAction() = assertEquals(CaptionKind.NoNfc, kind(nfcAvailable = false, nfcEnabled = false))

    @Test fun lockedWithoutAnEndShowsLocked() {
        assertEquals(CaptionKind.Locked, kind(state = LockState.LOCKED_APP))
        assertEquals(CaptionKind.Locked, kind(state = LockState.LOCKED_NFC))
    }

    @Test fun lockedIgnoresNfcAvailability() =
        assertEquals(CaptionKind.Locked, kind(LockState.LOCKED_APP, nfcEnabled = false, hasCard = false))

    @Test fun timedLockShowsWhatIsLeft() {
        assertEquals(CaptionKind.Timed, kind(LockState.LOCKED_APP, msLeft = 1L))
        assertEquals(CaptionKind.Ending, kind(LockState.LOCKED_APP, msLeft = 0L))
        assertEquals(CaptionKind.Ending, kind(LockState.LOCKED_APP, msLeft = -50L))
    }

    @Test fun pauseWinsOverTheLockText() = assertEquals(CaptionKind.Paused, kind(LockState.LOCKED_NFC, paused = true, msLeft = 9_000L))

    @Test fun busyWinsOverEverything() {
        assertEquals(CaptionKind.Busy, kind(busy = Busy.LOCKING))
        assertEquals(CaptionKind.Busy, kind(LockState.LOCKED_APP, busy = Busy.UNLOCKING, paused = true))
    }
}
