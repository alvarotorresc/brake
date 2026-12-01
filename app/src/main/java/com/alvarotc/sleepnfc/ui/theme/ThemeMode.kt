package com.alvarotc.sleepnfc.ui.theme

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Effective theme: an explicit choice wins, SYSTEM follows the device. */
fun resolveDark(mode: ThemeMode, systemDark: Boolean): Boolean = when (mode) {
    ThemeMode.SYSTEM -> systemDark
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

private val Context.appearanceStore: DataStore<Preferences> by preferencesDataStore(name = "appearance")

/** Appearance only. Kept apart from the lock state store on purpose. */
class ThemeStore(context: Context) {
    private val ds = context.applicationContext.appearanceStore

    val mode: Flow<ThemeMode> = ds.data.map { p ->
        p[KEY]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM
    }

    suspend fun set(mode: ThemeMode) {
        ds.edit { it[KEY] = mode.name }
    }

    private companion object {
        val KEY = stringPreferencesKey("theme_mode")
    }
}
