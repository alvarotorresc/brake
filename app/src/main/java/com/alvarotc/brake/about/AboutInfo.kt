package com.alvarotc.brake.about

import com.alvarotc.brake.R
import com.alvarotc.brake.core.UiText
import com.alvarotc.brake.core.uiText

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
    fun format(versionName: String, versionCode: Int): UiText = uiText(R.string.about_version_format, versionName, versionCode)
}

/** What changed in this version, one line each. Edit when the version number changes. */
object WhatsNew {
    val items: List<Int> = listOf(
        R.string.about_new_1,
        R.string.about_new_2,
        R.string.about_new_3,
        R.string.about_new_4,
    )
}
