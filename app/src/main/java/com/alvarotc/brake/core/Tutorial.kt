package com.alvarotc.brake.core

import androidx.annotation.StringRes
import com.alvarotc.brake.R

/** The six first-run ideas, in order. One idea per step. */
enum class TutorialStep(val illustration: Illustration, @StringRes val title: Int, @StringRes val body: Int) {
    WHAT_IT_DOES(
        Illustration.TUT_WHAT_IT_DOES,
        R.string.tut_what_title,
        R.string.tut_what_body,
    ),
    KEY(
        Illustration.TUT_KEY,
        R.string.tut_key_title,
        R.string.tut_key_body,
    ),
    TWO_WAYS(
        Illustration.TUT_TWO_WAYS,
        R.string.tut_two_title,
        R.string.tut_two_body,
    ),
    WHAT_BLOCKS(
        Illustration.TUT_WHAT_BLOCKS,
        R.string.tut_blocks_title,
        R.string.tut_blocks_body,
    ),
    CODES(
        Illustration.TUT_CODES,
        R.string.tut_codes_title,
        R.string.tut_codes_body,
    ),
    CONNECTION(
        Illustration.TUT_CONNECTION,
        R.string.tut_connection_title,
        R.string.tut_connection_body,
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
    @StringRes
    fun primaryLabel(index: Int, connectionReady: Boolean): Int = when {
        !isLast(index) -> R.string.tut_next
        connectionReady -> R.string.tut_done
        else -> R.string.tut_setup
    }

    /** "Step 2 of 6", for the dots. */
    fun progressLabel(index: Int): UiText = uiText(R.string.tut_progress, clamp(index) + 1, steps.size)
}
