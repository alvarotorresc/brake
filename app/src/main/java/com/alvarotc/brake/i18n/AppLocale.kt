package com.alvarotc.brake.i18n

import android.app.LocaleManager
import android.content.Context
import android.os.LocaleList
import com.alvarotc.brake.core.AppLanguage

/**
 * The in-app language. minSdk is 33, so the platform [LocaleManager] does everything: it stores the choice per app,
 * survives restarts, and recreates the activity so the UI updates at once.
 */
object AppLocale {
    fun current(context: Context): AppLanguage =
        AppLanguage.fromTags(manager(context).applicationLocales.toLanguageTags())

    fun set(context: Context, language: AppLanguage) {
        manager(context).applicationLocales = LocaleList.forLanguageTags(language.tag)
    }

    private fun manager(context: Context): LocaleManager = context.getSystemService(LocaleManager::class.java)
}
