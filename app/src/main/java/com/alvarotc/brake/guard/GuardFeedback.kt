package com.alvarotc.brake.guard

import android.accessibilityservice.AccessibilityService
import com.alvarotc.brake.BrakeApp
import com.alvarotc.brake.core.FeedbackEvent

/** What the guard does when it catches a blocked section or website: go back, with a closed-door tap. */
object GuardFeedback {
    fun backOut(service: AccessibilityService): Boolean {
        val acted = service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
        // At most once every 5 s, whatever the lists say: the planner owns the limit.
        if (acted) (service.applicationContext as? BrakeApp)?.feedback?.play(FeedbackEvent.GUARD_BLOCKED)
        return acted
    }
}
