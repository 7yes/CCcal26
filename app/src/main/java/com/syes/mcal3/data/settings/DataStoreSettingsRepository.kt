package com.syes.mcal3.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.syes.mcal3.domain.settings.CALCULATOR_COUNT
import com.syes.mcal3.domain.settings.SettingsRepository
import com.syes.mcal3.domain.settings.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException

class DataStoreSettingsRepository(private val store: DataStore<Preferences>) : SettingsRepository {

    private object Keys {
        val theme = stringPreferencesKey("theme")
        val dynamicColor = booleanPreferencesKey("dynamic_color")
        val numberFormat = stringPreferencesKey("number_format")
        val grouping = booleanPreferencesKey("grouping")
        val haptics = stringPreferencesKey("haptics")
        val keySounds = booleanPreferencesKey("key_sounds")
        val angle = stringPreferencesKey("angle")
        val scientific = booleanPreferencesKey("scientific")
        val selected = intPreferencesKey("selected")
        fun name(i: Int) = stringPreferencesKey("name_$i")
        fun memory(i: Int) = stringPreferencesKey("memory_$i")
    }

    override val settings: Flow<UserSettings> = store.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map(::read)
        .distinctUntilChanged()

    override suspend fun update(transform: (UserSettings) -> UserSettings) {
        store.edit { prefs -> write(prefs, transform(read(prefs))) }
    }

    private fun read(p: Preferences): UserSettings {
        val d = UserSettings()
        return UserSettings(
            themeMode = enumOr(p[Keys.theme], d.themeMode),
            dynamicColor = p[Keys.dynamicColor] ?: d.dynamicColor,
            numberFormat = enumOr(p[Keys.numberFormat], d.numberFormat),
            grouping = p[Keys.grouping] ?: d.grouping,
            haptics = enumOr(p[Keys.haptics], d.haptics),
            keySounds = p[Keys.keySounds] ?: d.keySounds,
            angleUnit = enumOr(p[Keys.angle], d.angleUnit),
            scientific = p[Keys.scientific] ?: d.scientific,
            selected = (p[Keys.selected] ?: d.selected).coerceIn(0, CALCULATOR_COUNT - 1),
            names = List(CALCULATOR_COUNT) { p[Keys.name(it)].orEmpty() },
            memory = List(CALCULATOR_COUNT) { p[Keys.memory(it)] },
        )
    }

    private fun write(p: MutablePreferences, s: UserSettings) {
        p[Keys.theme] = s.themeMode.name
        p[Keys.dynamicColor] = s.dynamicColor
        p[Keys.numberFormat] = s.numberFormat.name
        p[Keys.grouping] = s.grouping
        p[Keys.haptics] = s.haptics.name
        p[Keys.keySounds] = s.keySounds
        p[Keys.angle] = s.angleUnit.name
        p[Keys.scientific] = s.scientific
        p[Keys.selected] = s.selected
        repeat(CALCULATOR_COUNT) { i ->
            val name = s.names.getOrNull(i).orEmpty()
            if (name.isBlank()) p.remove(Keys.name(i)) else p[Keys.name(i)] = name
            val memory = s.memory.getOrNull(i)
            if (memory == null) p.remove(Keys.memory(i)) else p[Keys.memory(i)] = memory
        }
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String?, default: T): T =
        name?.let { n -> enumValues<T>().firstOrNull { it.name == n } } ?: default
}
