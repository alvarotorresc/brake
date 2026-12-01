package com.alvarotc.sleepnfc.core

const val DEFAULT_PROFILE_ID = "default"
const val DEFAULT_PROFILE_NAME = "Default"

/** A named list of apps that pause together (D27). */
data class Profile(val id: String, val name: String, val apps: Set<String> = emptySet())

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
            is Outcome.Success -> Outcome.Success(s.copy(profiles = s.profiles + Profile(id, n.value)))
        }
    }

    fun rename(s: Snapshot, id: String, rawName: String): Outcome<Snapshot> {
        if (s.state.isLocked) return Outcome.Denied(Reason.LOCKED)
        if (s.profile(id) == null) return Outcome.Denied(Reason.UNKNOWN_PROFILE)
        return when (val n = checkName(s, rawName, ignoring = id)) {
            is Outcome.Denied -> n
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

    fun setDefault(s: Snapshot, id: String): Outcome<Snapshot> {
        if (s.state.isLocked) return Outcome.Denied(Reason.LOCKED)
        if (s.profile(id) == null) return Outcome.Denied(Reason.UNKNOWN_PROFILE)
        return Outcome.Success(s.copy(defaultProfileId = id))
    }

    fun setApps(s: Snapshot, id: String, apps: Set<String>, protectedPackages: Set<String>): Outcome<Snapshot> {
        if (s.state.isLocked) return Outcome.Denied(Reason.LOCKED)
        if (s.profile(id) == null) return Outcome.Denied(Reason.UNKNOWN_PROFILE)
        if (apps.any { it in protectedPackages }) return Outcome.Denied(Reason.PROTECTED_PACKAGE)
        return Outcome.Success(s.copy(profiles = s.profiles.map { if (it.id == id) it.copy(apps = apps) else it }))
    }
}

/** Plain-text storage for profiles. Names are cleaned of control characters, so those make safe separators. */
object ProfileCodec {
    private const val RECORD = '\u001e'
    private const val FIELD = '\u001f'
    private const val APPS = ','

    fun encode(profiles: List<Profile>): String =
        profiles.joinToString(RECORD.toString()) { "${it.id}$FIELD${it.name}$FIELD${it.apps.sorted().joinToString(APPS.toString())}" }

    fun decode(encoded: String?): List<Profile> {
        if (encoded.isNullOrEmpty()) return emptyList()
        return encoded.split(RECORD).mapNotNull { rec ->
            val f = rec.split(FIELD)
            if (f.size != 3 || f[0].isEmpty() || f[1].isEmpty()) null
            else Profile(f[0], f[1], f[2].split(APPS).filter { it.isNotEmpty() }.toSet())
        }
    }

    /**
     * Profiles to load: the stored ones, or on first run (nothing stored) the old single list as "Default".
     * Never empty.
     */
    fun migrate(legacyBlocked: Set<String>, encoded: String?): List<Profile> =
        decode(encoded).ifEmpty { listOf(Profile(DEFAULT_PROFILE_ID, DEFAULT_PROFILE_NAME, legacyBlocked)) }
}
