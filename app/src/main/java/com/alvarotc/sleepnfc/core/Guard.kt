package com.alvarotc.sleepnfc.core

/** What the accessibility guard blocks right now. */
data class ActiveGuard(val sections: Set<Section>, val domains: Set<String>) {
    val isEmpty: Boolean get() = sections.isEmpty() && domains.isEmpty()
}

/** Pure rules for the always-on lists and for what is in force at a given moment. */
object GuardRules {
    fun setAlwaysSections(s: Snapshot, sections: Set<Section>): Outcome<Snapshot> =
        if (s.state.isLocked) Outcome.Denied(Reason.LOCKED) else Outcome.Success(s.copy(alwaysSections = sections))

    fun setAlwaysDomains(s: Snapshot, domains: Set<String>): Outcome<Snapshot> =
        if (s.state.isLocked) Outcome.Denied(Reason.LOCKED) else Outcome.Success(s.copy(alwaysDomains = domains))

    /** Always lists, plus the locked profile's lists while locked and no pause is in progress. */
    fun active(s: Snapshot, nowMillis: Long): ActiveGuard {
        val paused = s.pauseUntilMillis?.let { nowMillis < it } ?: false
        val profile = s.activeProfile.takeIf { s.state.isLocked && !paused }
        return ActiveGuard(
            sections = s.alwaysSections + profile?.sections.orEmpty(),
            domains = s.alwaysDomains + profile?.domains.orEmpty(),
        )
    }

    /** True when some list could ever be non-empty: the service is worth enabling. */
    fun couldBeActive(s: Snapshot): Boolean =
        s.alwaysSections.isNotEmpty() || s.alwaysDomains.isNotEmpty() || s.profiles.any { it.sections.isNotEmpty() || it.domains.isNotEmpty() }
}

/** The colon-separated value of Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES. */
object AccessibilityList {
    fun contains(current: String?, component: String): Boolean =
        current.orEmpty().split(':').any { it.equals(component, ignoreCase = true) }

    /** [current] with [component] appended once; other entries kept as they are. Null when it is already there. */
    fun withService(current: String?, component: String): String? {
        val entries = current.orEmpty().split(':').filter { it.isNotBlank() }
        if (entries.any { it.equals(component, ignoreCase = true) }) return null
        return (entries + component).joinToString(":")
    }
}
