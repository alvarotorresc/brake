package com.alvarotc.sleepnfc.core

/** Pure exclusion logic for the blockable-app list. */
object AppFilter {
    fun blockable(
        launcherPackages: Collection<String>,
        self: String,
        settings: String?,
        dialers: Collection<String?>,
        homes: Collection<String?>,
    ): List<String> {
        val excluded = buildSet {
            add(self)
            settings?.let(::add)
            dialers.forEach { it?.let(::add) }
            homes.forEach { it?.let(::add) }
        }
        return launcherPackages.distinct().filter { it !in excluded }
    }
}
