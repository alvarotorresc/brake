package com.alvarotc.brake.core

/** Which way a screen change moves, so the transition and its mirror agree. NONE is a plain fade. */
enum class NavDirection { FORWARD, BACK, NONE }

/** The full-screen pages of the app, above the tabs. */
enum class AppPage { LOADING, TUTORIAL, SETUP, CONNECT, READY }

/** Pages pushed over the Settings tab. */
enum class SubPage(val depth: Int) { ROOT(0), PROFILES(1), ALWAYS(1), HELP(1), ABOUT(1), PICKER(2), LICENSES(2) }

object PageNav {
    /** Connect is always pushed over what is under it and popped back. The first page after loading just fades in. */
    fun direction(from: AppPage, to: AppPage): NavDirection = when {
        from == to || from == AppPage.LOADING -> NavDirection.NONE
        to == AppPage.CONNECT -> NavDirection.FORWARD
        from == AppPage.CONNECT -> NavDirection.BACK
        else -> NavDirection.FORWARD
    }

    /** Deeper means forward, shallower means back. Pages at the same depth are siblings and just fade. */
    fun direction(from: SubPage, to: SubPage): NavDirection = when {
        to.depth > from.depth -> NavDirection.FORWARD
        to.depth < from.depth -> NavDirection.BACK
        else -> NavDirection.NONE
    }

    /** Where Back goes from a Settings sub-page. Null at the root. */
    fun parent(page: SubPage): SubPage? = when (page) {
        SubPage.ROOT -> null
        SubPage.PROFILES, SubPage.ALWAYS, SubPage.HELP, SubPage.ABOUT -> SubPage.ROOT
        SubPage.LICENSES -> SubPage.ABOUT
        SubPage.PICKER -> SubPage.PROFILES
    }

    /** Where Back goes from a full-screen page: Connect returns to Setup or to the app. Null when there is nowhere to go. */
    fun parent(page: AppPage, ready: Boolean): AppPage? =
        if (page == AppPage.CONNECT) (if (ready) AppPage.READY else AppPage.SETUP) else null

    /** Which page to show. The tutorial comes first, once; Connect is a flag raised from Setup or Settings. */
    fun resolve(loaded: Boolean, tutorialSeen: Boolean?, ready: Boolean, connecting: Boolean): AppPage = when {
        !loaded || tutorialSeen == null -> AppPage.LOADING
        !tutorialSeen -> AppPage.TUTORIAL
        connecting -> AppPage.CONNECT
        !ready -> AppPage.SETUP
        else -> AppPage.READY
    }
}
