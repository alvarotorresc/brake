package com.alvarotc.brake.core

/** The languages the app ships. [tag] is the BCP 47 tag; empty means "follow the system". */
enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    ENGLISH("en"),
    SPANISH("es"),
    ;

    companion object {
        /** Maps what the system stores (`""`, `"en"`, `"es-ES"`, `"en,es"`) to a choice; unknown tags mean system. */
        fun fromTags(tags: String?): AppLanguage {
            val first = tags?.split(',')?.firstOrNull()?.trim().orEmpty()
            val language = first.substringBefore('-').substringBefore('_').lowercase()
            return entries.firstOrNull { it.tag.isNotEmpty() && it.tag == language } ?: SYSTEM
        }
    }
}
