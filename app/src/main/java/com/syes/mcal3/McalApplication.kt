package com.syes.mcal3

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import androidx.datastore.preferences.preferencesDataStore
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.syes.mcal3.data.LegacyMigration
import com.syes.mcal3.data.history.HistoryDatabase
import com.syes.mcal3.data.history.RoomHistoryRepository
import com.syes.mcal3.data.settings.DataStoreSettingsRepository
import com.syes.mcal3.domain.history.HistoryRepository
import com.syes.mcal3.domain.settings.SettingsRepository
import com.syes.mcal3.widget.CalculatorWidgetReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private val Context.settingsStore by preferencesDataStore(name = "settings")

/** Manual dependency container: the app is small enough that a DI framework would only add weight. */
class AppContainer(context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val database = HistoryDatabase.create(context)
    val history: HistoryRepository = RoomHistoryRepository(database.historyDao())
    val settings: SettingsRepository = DataStoreSettingsRepository(context.settingsStore)

    /** Completes once data from older app versions has been imported. */
    val migration: Job = appScope.launch(Dispatchers.IO) {
        LegacyMigration(
            context.getSharedPreferences(LegacyMigration.PREFS_NAME, Context.MODE_PRIVATE),
            history,
            settings,
        ).run()
    }
}

class McalApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        publishWidgetPreview()
    }

    /**
     * Shows a live-rendered preview of the widget in the launcher's widget picker. The system
     * rate-limits this call, so it runs once per app version.
     */
    private fun publishWidgetPreview() {
        val prefs = getSharedPreferences("app", MODE_PRIVATE)
        // Bump PREVIEW_REVISION whenever the widget's look changes so the picker refreshes.
        val version = "${packageManager.getPackageInfo(packageName, 0).longVersionCode}.$PREVIEW_REVISION"
        if (prefs.getString(KEY_PREVIEW_VERSION, null) == version) return
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            val ok = runCatching {
                GlanceAppWidgetManager(this@McalApplication).setWidgetPreviews(CalculatorWidgetReceiver::class)
            }.getOrNull()
            if (ok != null) prefs.edit { putString(KEY_PREVIEW_VERSION, version) }
        }
    }

    private companion object {
        const val KEY_PREVIEW_VERSION = "widget_preview_revision"
        const val PREVIEW_REVISION = 2
    }
}

val Context.appContainer: AppContainer get() = (applicationContext as McalApplication).container
