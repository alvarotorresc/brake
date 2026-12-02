package com.alvarotc.brake.core

import java.time.ZoneId

const val DEFAULT_PROFILE_ID = "default"
const val DEFAULT_PROFILE_NAME = "Default"

/** A named list of apps that pause together (D27). */
data class Profile(
    val id: String,
    val name: String,
    val apps: Set<String> = emptySet(),
    val schedule: Schedule? = null,
    val pauseAllowed: Boolean = false,
    val sections: Set<Section> = emptySet(),
    val domains: Set<String> = emptySet(),
)

/** Pure profile rules. Every edit is refused while locked (D15). */
object ProfileRules {
    const val MAX_NAME = 24

    /** Strips control characters and collapses whitespace. */
    fun cleanName(raw: String): String = raw.filter { !it.isISOControl() }.trim().replace(Regex("\\s+"), " ").take(MAX_NAME).trim()

    private fun checkName(s: Snapshot, raw: String, ignoring: String? = null): Outcome<String> {
        val name = cleanName(raw)
        if (name.isEmpty()) return Outcome.Denied(Reason.INVALID_NAME)
        if (s.profiles.any { it.id != ignoring && it.name.equals(name, ignoreCase = true) }) return Outcome.Denied(Reason.NAME_TAKEN)
        return Outcome.Success(name)
    }

    fun create(s: Snapshot, id: String, rawName: String): Outcome<Snapshot> {
        if (s.state.isLocked) return Outcome.Denied(Reason.LOCKED)
        return when (val n = checkName(s, rawName)) {
            is Outcome.Denied -> n
            is Outcome.NeedsConfirmation -> n
            is Outcome.Success -> Outcome.Success(s.copy(profiles = s.profiles + Profile(id, n.value)))
        }
    }

    fun rename(s: Snapshot, id: String, rawName: String): Outcome<Snapshot> {
        if (s.state.isLocked) return Outcome.Denied(Reason.LOCKED)
        if (s.profile(id) == null) return Outcome.Denied(Reason.UNKNOWN_PROFILE)
        return when (val n = checkName(s, rawName, ignoring = id)) {
            is Outcome.Denied -> n
            is Outcome.NeedsConfirmation -> n
            is Outcome.Success -> Outcome.Success(s.copy(profiles = s.profiles.map { if (it.id == id) it.copy(name = n.value) else it }))
        }
    }

    /** The last profile cannot go. Deleting the default hands the role to the first one left. */
    fun delete(s: Snapshot, id: String): Outcome<Snapshot> {
        if (s.state.isLocked) return Outcome.Denied(Reason.LOCKED)
        if (s.profile(id) == null) return Outcome.Denied(Reason.UNKNOWN_PROFILE)
        if (s.profiles.size <= 1) return Outcome.Denied(Reason.LAST_PROFILE)
        val left = s.profiles.filter { it.id != id }
        val default = if (s.defaultProfileId == id) left.first().id else s.defaultProfileId
        return Outcome.Success(s.copy(profiles = left, defaultProfileId = default))
    }

    /** A profile as it was just before it was deleted, enough to put it back where it was. */
    data class Deleted(val profile: Profile, val index: Int, val wasDefault: Boolean)

    /** What [delete] would remove, or null when the profile is not there. */
    fun deleted(s: Snapshot, id: String): Deleted? {
        val i = s.profiles.indexOfFirst { it.id == id }
        return if (i < 0) null else Deleted(s.profiles[i], i, s.defaultProfileId == id)
    }

    /** Undo of [delete]. Refused while locked, when the name was taken in the meantime or the id is back already. */
    fun restore(s: Snapshot, d: Deleted): Outcome<Snapshot> {
        if (s.state.isLocked) return Outcome.Denied(Reason.LOCKED)
        if (s.profile(d.profile.id) != null) return Outcome.Denied(Reason.NAME_TAKEN)
        if (s.profiles.any { it.name.equals(d.profile.name, ignoreCase = true) }) return Outcome.Denied(Reason.NAME_TAKEN)
        val profiles = s.profiles.toMutableList().apply { add(d.index.coerceIn(0, size), d.profile) }
        return Outcome.Success(s.copy(profiles = profiles, defaultProfileId = if (d.wasDefault) d.profile.id else s.defaultProfileId))
    }

    /** Why [raw] cannot be a profile name (empty, or taken by another profile), or null when it can. */
    fun nameProblem(s: Snapshot, raw: String, ignoring: String? = null): Reason? =
        (checkName(s, raw, ignoring) as? Outcome.Denied)?.reason

    fun setDefault(s: Snapshot, id: String): Outcome<Snapshot> {
        if (s.state.isLocked) return Outcome.Denied(Reason.LOCKED)
        if (s.profile(id) == null) return Outcome.Denied(Reason.UNKNOWN_PROFILE)
        return Outcome.Success(s.copy(defaultProfileId = id))
    }

    /** A null [schedule] clears it. */
    fun setSchedule(s: Snapshot, id: String, schedule: Schedule?): Outcome<Snapshot> {
        if (s.state.isLocked) return Outcome.Denied(Reason.LOCKED)
        if (s.profile(id) == null) return Outcome.Denied(Reason.UNKNOWN_PROFILE)
        if (schedule != null && !ScheduleRules.isValid(schedule)) return Outcome.Denied(Reason.INVALID_SCHEDULE)
        return Outcome.Success(s.copy(profiles = s.profiles.map { if (it.id == id) it.copy(schedule = schedule) else it }))
    }

    fun setApps(s: Snapshot, id: String, apps: Set<String>, protectedPackages: Set<String>): Outcome<Snapshot> {
        if (s.state.isLocked) return Outcome.Denied(Reason.LOCKED)
        if (s.profile(id) == null) return Outcome.Denied(Reason.UNKNOWN_PROFILE)
        if (apps.any { it in protectedPackages }) return Outcome.Denied(Reason.PROTECTED_PACKAGE)
        return Outcome.Success(s.copy(profiles = s.profiles.map { if (it.id == id) it.copy(apps = apps) else it }))
    }

    fun setPauseAllowed(s: Snapshot, id: String, allowed: Boolean): Outcome<Snapshot> =
        editProfile(s, id) { it.copy(pauseAllowed = allowed) }

    fun setSections(s: Snapshot, id: String, sections: Set<Section>): Outcome<Snapshot> =
        editProfile(s, id) { it.copy(sections = sections) }

    /** [domains] arrive already normalised by the caller. */
    fun setDomains(s: Snapshot, id: String, domains: Set<String>): Outcome<Snapshot> =
        editProfile(s, id) { it.copy(domains = domains) }

    private fun editProfile(s: Snapshot, id: String, change: (Profile) -> Profile): Outcome<Snapshot> {
        if (s.state.isLocked) return Outcome.Denied(Reason.LOCKED)
        if (s.profile(id) == null) return Outcome.Denied(Reason.UNKNOWN_PROFILE)
        return Outcome.Success(s.copy(profiles = s.profiles.map { if (it.id == id) change(it) else it }))
    }
}

/**
 * Plain-text storage for profiles. Names are cleaned of control characters, so those make safe separators.
 * A record is id, name, apps, schedule (empty when none), then optional `key=value` tags in any order:
 * `pause=1`, `sec=NAME,NAME`, `dom=host,host`. Unknown tags are ignored. Records written before the tags existed
 * have three or four fields and read the same.
 */
object ProfileCodec {
    private const val RECORD = '\u001e'
    private const val FIELD = '\u001f'
    private const val APPS = ','
    private const val TAG_PAUSE = "pause"
    private const val TAG_SECTIONS = "sec"
    private const val TAG_DOMAINS = "dom"

    fun encode(profiles: List<Profile>): String =
        profiles.joinToString(RECORD.toString()) {
            val base = "${it.id}$FIELD${it.name}$FIELD${it.apps.sorted().joinToString(APPS.toString())}"
            val tags = buildList {
                if (it.pauseAllowed) add("$TAG_PAUSE=1")
                if (it.sections.isNotEmpty()) add("$TAG_SECTIONS=${it.sections.map(Section::name).sorted().joinToString(APPS.toString())}")
                val domains = it.domains.filter(::safeDomain).sorted()
                if (domains.isNotEmpty()) add("$TAG_DOMAINS=${domains.joinToString(APPS.toString())}")
            }
            // Without tags the three- and four-field forms stay as they were, so older data and newer data read the same.
            when {
                tags.isNotEmpty() -> (listOf(base, ScheduleCodec.encode(it.schedule)) + tags).joinToString(FIELD.toString())
                it.schedule == null -> base
                else -> "$base$FIELD${ScheduleCodec.encode(it.schedule)}"
            }
        }

    private fun safeDomain(d: String) = d.isNotBlank() && d.none { it == RECORD || it == FIELD || it == APPS }

    fun decode(encoded: String?): List<Profile> {
        if (encoded.isNullOrEmpty()) return emptyList()
        return encoded.split(RECORD).mapNotNull { rec ->
            val f = rec.split(FIELD)
            if (f.size < 3 || f[0].isEmpty() || f[1].isEmpty()) return@mapNotNull null
            val tags = f.drop(4).mapNotNull { t -> t.indexOf('=').takeIf { it > 0 }?.let { t.substring(0, it) to t.substring(it + 1) } }.toMap()
            Profile(
                id = f[0],
                name = f[1],
                apps = f[2].split(APPS).filter { it.isNotEmpty() }.toSet(),
                schedule = f.getOrNull(3)?.let(ScheduleCodec::decode),
                pauseAllowed = tags[TAG_PAUSE] == "1",
                sections = tags[TAG_SECTIONS]?.split(APPS)?.mapNotNull { n -> Section.entries.firstOrNull { it.name == n } }?.toSet().orEmpty(),
                domains = tags[TAG_DOMAINS]?.split(APPS)?.filter { it.isNotBlank() }?.toSet().orEmpty(),
            )
        }
    }

    /**
     * Profiles to load: the stored ones, or on first run (nothing stored) the old single list as "Default".
     * Never empty.
     */
    fun migrate(legacyBlocked: Set<String>, encoded: String?): List<Profile> =
        decode(encoded).ifEmpty { listOf(Profile(DEFAULT_PROFILE_ID, DEFAULT_PROFILE_NAME, legacyBlocked)) }
}

/** Who may pause and when: one 5-minute pause per local calendar day, never in strict mode. */
object PauseRules {
    fun dayOf(nowMillis: Long, zone: ZoneId): String = java.time.Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate().toString()

    /** Why a pause cannot start now, with the time left on what refused it (strict mode); null when it can. */
    fun denial(s: Snapshot, nowMillis: Long, zone: ZoneId): Pair<Reason, Long?>? {
        if (!s.state.isLocked) return Reason.NOT_LOCKED to null
        if (s.pauseUntilMillis != null) return Reason.PAUSE_ACTIVE to null
        if (!s.activeProfile.pauseAllowed) return Reason.PAUSE_NOT_ALLOWED to null
        val strictLeft = s.strictUntilMillis?.let { it - nowMillis } ?: 0L
        if (strictLeft > 0) return Reason.STRICT_MODE to strictLeft
        if (s.lastPauseDay == dayOf(nowMillis, zone)) return Reason.PAUSE_USED_TODAY to null
        return null
    }
}
