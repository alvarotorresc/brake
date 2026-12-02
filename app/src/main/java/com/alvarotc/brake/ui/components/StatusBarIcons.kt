package com.alvarotc.brake.ui.components

/**
 * Whether the status bar icons should be light while the flood moves. They switch at 0.45 going up and at 0.55
 * going down, not at frame 0 of the rise, when the paper is still showing. [rising] is the direction the flood heads.
 */
fun floodIconsLight(progress: Float, rising: Boolean): Boolean = if (rising) progress > 0.45f else progress >= 0.55f
