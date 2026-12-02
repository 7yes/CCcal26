package com.syes.mcal3.data

import android.content.SharedPreferences
import androidx.core.content.edit
import com.syes.mcal3.domain.history.HistoryRepository
import com.syes.mcal3.domain.settings.CALCULATOR_COUNT
import com.syes.mcal3.domain.settings.SettingsRepository
import org.json.JSONArray

/**
 * Moves data from the first version of the app (SharedPreferences + JSON) into Room and
 * DataStore, then deletes the old file's keys. Safe to call on every launch.
 */
class LegacyMigration(
    private val prefs: SharedPreferences,
    private val history: HistoryRepository,
    private val settings: SettingsRepository,
) {
    suspend fun run() {
        if (prefs.all.isEmpty()) return
        repeat(CALCULATOR_COUNT) { calc ->
            val json = prefs.getString(historyKey(calc), null) ?: return@repeat
            val entries = runCatching {
                val array = JSONArray(json)
                List(array.length()) { i -> array.getJSONObject(i) }
            }.getOrDefault(emptyList())
            // Stored newest first; record oldest first so the order is preserved.
            entries.asReversed().forEach { o ->
                runCatching { history.record(calc, o.getString("e"), o.getString("r"), o.getLong("t")) }
            }
        }
        if (prefs.contains(KEY_SELECTED)) {
            val selected = prefs.getInt(KEY_SELECTED, 0).coerceIn(0, CALCULATOR_COUNT - 1)
            settings.update { it.copy(selected = selected) }
        }
        prefs.edit { clear() }
    }

    private fun historyKey(i: Int) = "calc_${i}_history"

    companion object {
        const val PREFS_NAME = "calculators"
        private const val KEY_SELECTED = "selected"
    }
}
