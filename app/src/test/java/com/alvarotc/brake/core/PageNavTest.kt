package com.alvarotc.brake.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PageNavTest {
    @Test fun subPagesGoForwardWhenDeeperAndBackWhenShallower() {
        assertEquals(NavDirection.FORWARD, PageNav.direction(SubPage.ROOT, SubPage.PROFILES))
        assertEquals(NavDirection.FORWARD, PageNav.direction(SubPage.PROFILES, SubPage.PICKER))
        assertEquals(NavDirection.BACK, PageNav.direction(SubPage.PICKER, SubPage.PROFILES))
        assertEquals(NavDirection.BACK, PageNav.direction(SubPage.ALWAYS, SubPage.ROOT))
    }

    @Test fun helpAndAboutAreSettingsSubPages() {
        assertEquals(NavDirection.FORWARD, PageNav.direction(SubPage.ROOT, SubPage.HELP))
        assertEquals(NavDirection.FORWARD, PageNav.direction(SubPage.ABOUT, SubPage.LICENSES))
        assertEquals(SubPage.ROOT, PageNav.parent(SubPage.HELP))
        assertEquals(SubPage.ABOUT, PageNav.parent(SubPage.LICENSES))
    }

    @Test fun siblingsAndSamePageJustFade() {
        assertEquals(NavDirection.NONE, PageNav.direction(SubPage.PROFILES, SubPage.ALWAYS))
        assertEquals(NavDirection.NONE, PageNav.direction(SubPage.ROOT, SubPage.ROOT))
    }

    @Test fun backIsAlwaysTheMirrorOfForward() {
        SubPage.entries.forEach { a ->
            SubPage.entries.forEach { b ->
                val ab = PageNav.direction(a, b)
                val ba = PageNav.direction(b, a)
                val mirror = when (ab) {
                    NavDirection.FORWARD -> NavDirection.BACK
                    NavDirection.BACK -> NavDirection.FORWARD
                    NavDirection.NONE -> NavDirection.NONE
                }
                assertEquals("$a -> $b", mirror, ba)
            }
        }
    }

    @Test fun parentsLeadToTheRoot() {
        assertNull(PageNav.parent(SubPage.ROOT))
        assertEquals(SubPage.ROOT, PageNav.parent(SubPage.PROFILES))
        assertEquals(SubPage.ROOT, PageNav.parent(SubPage.ALWAYS))
        assertEquals(SubPage.PROFILES, PageNav.parent(SubPage.PICKER))
        SubPage.entries.forEach { start ->
            var p: SubPage? = start
            var steps = 0
            while (p != null && p != SubPage.ROOT) { p = PageNav.parent(p); steps++ }
            assertEquals(SubPage.ROOT, p)
            assertEquals(start.depth, steps)
        }
    }

    @Test fun connectIsPushedAndPopped() {
        assertEquals(NavDirection.FORWARD, PageNav.direction(AppPage.READY, AppPage.CONNECT))
        assertEquals(NavDirection.FORWARD, PageNav.direction(AppPage.SETUP, AppPage.CONNECT))
        assertEquals(NavDirection.BACK, PageNav.direction(AppPage.CONNECT, AppPage.SETUP))
        assertEquals(NavDirection.BACK, PageNav.direction(AppPage.CONNECT, AppPage.READY))
    }

    @Test fun tutorialHandsOffForwardAndFirstPageFades() {
        assertEquals(NavDirection.FORWARD, PageNav.direction(AppPage.TUTORIAL, AppPage.SETUP))
        assertEquals(NavDirection.NONE, PageNav.direction(AppPage.LOADING, AppPage.TUTORIAL))
        assertEquals(NavDirection.NONE, PageNav.direction(AppPage.LOADING, AppPage.READY))
    }

    @Test fun connectParentDependsOnWhetherTheAppIsReady() {
        assertEquals(AppPage.SETUP, PageNav.parent(AppPage.CONNECT, ready = false))
        assertEquals(AppPage.READY, PageNav.parent(AppPage.CONNECT, ready = true))
        assertNull(PageNav.parent(AppPage.READY, ready = true))
        assertNull(PageNav.parent(AppPage.SETUP, ready = false))
    }

    @Test fun resolveWaitsForLoadingAndForTheFlag() {
        assertEquals(AppPage.LOADING, PageNav.resolve(loaded = false, tutorialSeen = true, ready = true, connecting = false))
        assertEquals(AppPage.LOADING, PageNav.resolve(loaded = true, tutorialSeen = null, ready = true, connecting = false))
    }

    @Test fun tutorialComesFirstEvenWhenAlreadyReady() {
        assertEquals(AppPage.TUTORIAL, PageNav.resolve(loaded = true, tutorialSeen = false, ready = true, connecting = false))
        assertEquals(AppPage.TUTORIAL, PageNav.resolve(loaded = true, tutorialSeen = false, ready = false, connecting = true))
    }

    @Test fun afterTheTutorialItIsConnectSetupOrTheApp() {
        assertEquals(AppPage.CONNECT, PageNav.resolve(true, true, ready = false, connecting = true))
        assertEquals(AppPage.CONNECT, PageNav.resolve(true, true, ready = true, connecting = true))
        assertEquals(AppPage.SETUP, PageNav.resolve(true, true, ready = false, connecting = false))
        assertEquals(AppPage.READY, PageNav.resolve(true, true, ready = true, connecting = false))
    }
}
