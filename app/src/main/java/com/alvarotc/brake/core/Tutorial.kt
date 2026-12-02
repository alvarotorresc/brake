package com.alvarotc.brake.core

/** The six first-run ideas, in order. One idea per step. */
enum class TutorialStep(val illustration: Illustration, val title: String, val body: String) {
    WHAT_IT_DOES(
        Illustration.TUT_WHAT_IT_DOES,
        "Pause the apps that pull you in.",
        "Pick the apps, sections and websites that cost you time. When you lock, they stop opening until you unlock.",
    ),
    KEY(
        Illustration.TUT_KEY,
        "Any NFC tag is a key.",
        "A key can be a card, a sticker or a keychain. Keep it somewhere you have to get up for. " +
            "Tap it on the back of the phone to lock, and tap it again to unlock.",
    ),
    TWO_WAYS(
        Illustration.TUT_TWO_WAYS,
        "Two ways to lock.",
        "A lock started with the key can only be ended with the key. A lock started from the app can also be ended from the app.",
    ),
    WHAT_BLOCKS(
        Illustration.TUT_WHAT_BLOCKS,
        "Apps, sections, websites.",
        "Block a whole app, or only one part of it, like Reels or Shorts. " +
            "Add websites too, and group it all into profiles such as Work or Night.",
    ),
    CODES(
        Illustration.TUT_CODES,
        "A way out if you lose your key.",
        "When you pair a key, the app gives you 3 emergency codes. Each one works once and unlocks the phone. " +
            "Keep them somewhere that is not this phone.",
    ),
    CONNECTION(
        Illustration.TUT_CONNECTION,
        "One last step.",
        "To pause other apps, Android asks for a one-time permission. The next screen walks you through it. You need to be on Wi-Fi.",
    ),
}

/** Position in the tutorial and what the buttons do. Pure, so the pager only draws it. */
object TutorialNav {
    val steps: List<TutorialStep> = TutorialStep.entries
    val last: Int get() = steps.lastIndex

    fun clamp(index: Int): Int = index.coerceIn(0, last)

    fun isFirst(index: Int) = index <= 0
    fun isLast(index: Int) = index >= last

    /** The step the Next button goes to. On the last step there is none: the button hands off. */
    fun next(index: Int): Int? = if (isLast(index)) null else clamp(index) + 1

    /** The step Back goes to. None on the first step, where Back is hidden. */
    fun back(index: Int): Int? = if (isFirst(index)) null else clamp(index) - 1

    /** Label of the main button. The last step hands off to Setup, unless the connection is already working. */
    fun primaryLabel(index: Int, connectionReady: Boolean): String = when {
        !isLast(index) -> "Next"
        connectionReady -> "Done"
        else -> "Set up connection"
    }

    /** "Step 2 of 6", for the dots. */
    fun progressLabel(index: Int): String = "Step ${clamp(index) + 1} of ${steps.size}"
}
