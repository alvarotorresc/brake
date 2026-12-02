package com.alvarotc.brake.about

/** One open-source component and where its licence text lives (a file in assets/licenses). */
data class LicenseEntry(val name: String, val license: String, val file: String)

/** Reads assets/licenses/index.txt: `name | licence | file`, blank lines and `#` comments skipped. */
object LicenseCatalog {
    const val FOLDER = "licenses"
    const val INDEX = "index.txt"

    fun parse(text: String): List<LicenseEntry> = text.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") }
        .mapNotNull { line ->
            val parts = line.split('|').map { it.trim() }
            if (parts.size == 3 && parts.none { it.isEmpty() }) LicenseEntry(parts[0], parts[1], parts[2]) else null
        }
        .toList()
}

/** The author's links, as the About screen opens them. */
object AboutLinks {
    const val WEBSITE = "https://alvarotc.com"
    const val GITHUB = "https://github.com/alvarotorresc"
}

object AppVersion {
    /** "0.1.0 (build 1)": the line the About screen shows and copies. */
    fun format(versionName: String, versionCode: Int): String = "$versionName (build $versionCode)"
}

/** What changed in this version, one line each. Edit when the version number changes. */
object WhatsNew {
    val items: List<String> = listOf(
        "New look: warm paper, cobalt and Phosphor icons.",
        "Tap the ? next to anything unclear for a short explanation, or open Help in Settings.",
        "Sounds and haptics for lock, unlock and pairing, each with its own switch.",
        "Messages float at the bottom and leave on their own.",
    )
}
