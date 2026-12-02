package com.alvarotc.sleepnfc.core

/** Edits to a set of blocked domains typed by the user. */
object DomainList {
    /** [current] plus the normalised [raw], or null when [raw] is not a domain. */
    fun add(current: Set<String>, raw: String): Set<String>? = Domains.normalize(raw)?.let { current + it }
}

/** [this] with [item] present or absent. */
fun <T> Set<T>.with(item: T, present: Boolean): Set<T> = if (present) this + item else this - item
