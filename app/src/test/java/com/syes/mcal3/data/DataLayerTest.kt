package com.syes.mcal3.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.syes.mcal3.data.history.HistoryDatabase
import com.syes.mcal3.data.history.RoomHistoryRepository
import com.syes.mcal3.data.settings.DataStoreSettingsRepository
import com.syes.mcal3.domain.calc.AngleUnit
import com.syes.mcal3.domain.history.HistoryRepository
import com.syes.mcal3.domain.settings.HapticStrength
import com.syes.mcal3.domain.settings.NumberFormatOption
import com.syes.mcal3.domain.settings.ThemeMode
import com.syes.mcal3.domain.settings.UserSettings
import com.syes.mcal3.testutil.FakeHistoryRepository
import com.syes.mcal3.testutil.FakeSettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomHistoryRepositoryTest {
    private lateinit var db: HistoryDatabase
    private lateinit var repo: RoomHistoryRepository

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HistoryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = RoomHistoryRepository(db.historyDao())
    }

    @After fun tearDown() = db.close()

    @Test fun ordersPinnedFirstThenNewest() = runBlocking {
        repo.record(0, "1+1", "2", 100)
        repo.record(0, "2+2", "4", 200)
        repo.record(0, "3+3", "6", 300)
        val oldest = repo.observe(0).first().last()
        repo.setPinned(oldest.id, true)
        assertEquals(listOf("1+1", "3+3", "2+2"), repo.observe(0).first().map { it.expression })
    }

    @Test fun calculatorsAreSeparateAndCounted() = runBlocking {
        repo.record(0, "1+1", "2", 1)
        repo.record(2, "5×5", "25", 2)
        repo.record(2, "6×6", "36", 3)
        assertEquals(listOf("1+1"), repo.observe(0).first().map { it.expression })
        assertEquals(listOf(1, 0, 2), repo.observeCounts().first())
    }

    @Test fun duplicateMovesToTopInsteadOfRepeating() = runBlocking {
        repo.record(0, "1+1", "2", 1)
        repo.record(0, "2+2", "4", 2)
        repo.record(0, "1+1", "2", 3)
        assertEquals(listOf("1+1", "2+2"), repo.observe(0).first().map { it.expression })
    }

    @Test fun keepsAtMostTheLimitButNeverDropsPinned() = runBlocking {
        repo.record(0, "0+0", "0", 0)
        repo.setPinned(repo.all(0).single().id, true)
        repeat(HistoryRepository.LIMIT + 5) { repo.record(0, "1+$it", "${1 + it}", 1L + it) }
        val all = repo.all(0)
        assertEquals(HistoryRepository.LIMIT + 1, all.size)
        assertTrue(all.first().pinned)
        assertEquals("1+${HistoryRepository.LIMIT + 4}", all[1].expression)
    }

    @Test fun searchFindsExpressionResultAndNoteCaseInsensitively() = runBlocking {
        repo.record(0, "12×3", "36", 1)
        repo.record(0, "50+50", "100", 2)
        repo.setNote(repo.all(0).first { it.result == "100" }.id, "  Groceries ")
        assertEquals(listOf("12×3"), repo.observe(0, "×").first().map { it.expression })
        assertEquals(listOf("12×3"), repo.observe(0, "36").first().map { it.expression })
        assertEquals(listOf("50+50"), repo.observe(0, "grocer").first().map { it.expression })
        assertEquals("Groceries", repo.all(0).first { it.result == "100" }.note)
    }

    @Test fun searchWildcardsAreLiteral() = runBlocking {
        repo.record(0, "50%+1", "1.5", 1)
        repo.record(0, "7+7", "14", 2)
        assertEquals(listOf("50%+1"), repo.observe(0, "%").first().map { it.expression })
        assertTrue(repo.observe(0, "_").first().isEmpty())
    }

    @Test fun deleteAndRestoreKeepEverything() = runBlocking {
        repo.record(0, "1+1", "2", 1)
        val entry = repo.all(0).single()
        repo.setPinned(entry.id, true)
        repo.setNote(entry.id, "note")
        val full = repo.all(0).single()
        repo.delete(full.id)
        assertTrue(repo.all(0).isEmpty())
        repo.restore(full)
        assertEquals(full, repo.all(0).single())
    }

    @Test fun clearKeepsPinned() = runBlocking {
        repo.record(0, "1+1", "2", 1)
        repo.record(0, "2+2", "4", 2)
        repo.setPinned(repo.all(0).last().id, true)
        repo.clearUnpinned(0)
        assertEquals(listOf("1+1"), repo.all(0).map { it.expression })
    }
}

class DataStoreSettingsRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @After fun tearDown() = scope.cancel()

    private fun repo() = DataStoreSettingsRepository(
        PreferenceDataStoreFactory.create(scope = scope) { tmp.root.resolve("settings.preferences_pb") },
    )

    @Test fun defaultsWhenEmpty() = runBlocking {
        assertEquals(UserSettings(), repo().settings.first())
    }

    @Test fun everyFieldRoundTrips() = runBlocking {
        val repo = repo()
        val custom = UserSettings(
            themeMode = ThemeMode.Light, dynamicColor = true, numberFormat = NumberFormatOption.SpaceComma,
            grouping = false, haptics = HapticStrength.Off, keySounds = true, angleUnit = AngleUnit.Radians,
            scientific = true, selected = 2, names = listOf("Work", "", "Trip"), memory = listOf(null, "12.5", "-3"),
        )
        repo.update { custom }
        assertEquals(custom, repo.settings.first())
    }

    @Test fun clearingNameAndMemoryRemovesThem() = runBlocking {
        val repo = repo()
        repo.update { it.copy(names = listOf("A", "B", "C"), memory = listOf("1", "2", "3")) }
        repo.update { it.copy(names = listOf("", "B", "C"), memory = listOf(null, "2", "3")) }
        val s = repo.settings.first()
        assertEquals("", s.names[0])
        assertEquals(null, s.memory[0])
    }
}

@RunWith(AndroidJUnit4::class)
class LegacyMigrationTest {
    @Test fun importsOldHistoryAndSelectionThenCleansUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("legacy-test", Context.MODE_PRIVATE)
        prefs.edit()
            .putString("calc_0_history", """[{"e":"2+2","r":"4","t":200},{"e":"1+1","r":"2","t":100}]""")
            .putString("calc_2_history", "not json")
            .putString("calc_1_expression", "9×9")
            .putInt("selected", 2)
            .commit()
        val history = FakeHistoryRepository()
        val settings = FakeSettingsRepository()

        LegacyMigration(prefs, history, settings).run()

        assertEquals(listOf("2+2", "1+1"), history.all(0).map { it.expression })
        assertTrue(history.all(2).isEmpty())
        assertEquals(2, settings.state.value.selected)
        assertTrue("old keys removed", prefs.all.isEmpty())

        LegacyMigration(prefs, history, settings).run()
        assertEquals("running again changes nothing", 2, history.all(0).size)
    }
}
