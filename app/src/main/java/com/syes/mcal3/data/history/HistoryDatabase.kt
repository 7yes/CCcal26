package com.syes.mcal3.data.history

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import com.syes.mcal3.domain.history.HistoryEntry
import com.syes.mcal3.domain.history.HistoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(tableName = "history", indices = [Index(value = ["calculator", "timestamp"])])
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val calculator: Int,
    val expression: String,
    val result: String,
    val timestamp: Long,
    val pinned: Boolean = false,
    val note: String = "",
)

data class CalculatorCount(val calculator: Int, val count: Int)

@Dao
interface HistoryDao {
    @Query(
        """
        SELECT * FROM history
        WHERE calculator = :calculator
          AND (:query = '' OR expression LIKE '%' || :query || '%' ESCAPE '\'
               OR result LIKE '%' || :query || '%' ESCAPE '\'
               OR note LIKE '%' || :query || '%' ESCAPE '\')
        ORDER BY pinned DESC, timestamp DESC, id DESC
        """,
    )
    fun observe(calculator: Int, query: String): Flow<List<HistoryEntity>>

    @Query("SELECT calculator, COUNT(*) AS count FROM history GROUP BY calculator")
    fun observeCounts(): Flow<List<CalculatorCount>>

    @Query("SELECT * FROM history WHERE calculator = :calculator ORDER BY pinned DESC, timestamp DESC, id DESC")
    suspend fun all(calculator: Int): List<HistoryEntity>

    @Insert
    suspend fun insert(entity: HistoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: HistoryEntity)

    @Query(
        "DELETE FROM history WHERE calculator = :calculator AND pinned = 0 " +
            "AND expression = :expression AND result = :result",
    )
    suspend fun deleteUnpinnedDuplicates(calculator: Int, expression: String, result: String)

    @Query(
        """
        DELETE FROM history WHERE calculator = :calculator AND pinned = 0 AND id NOT IN (
            SELECT id FROM history WHERE calculator = :calculator AND pinned = 0
            ORDER BY timestamp DESC, id DESC LIMIT :keep
        )
        """,
    )
    suspend fun pruneUnpinned(calculator: Int, keep: Int)

    @Query("UPDATE history SET pinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)

    @Query("UPDATE history SET note = :note WHERE id = :id")
    suspend fun setNote(id: Long, note: String)

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM history WHERE calculator = :calculator AND pinned = 0")
    suspend fun clearUnpinned(calculator: Int)

    /** Adds an entry, replacing an identical unpinned one and keeping at most [keep] unpinned entries. */
    @Transaction
    suspend fun record(entity: HistoryEntity, keep: Int) {
        deleteUnpinnedDuplicates(entity.calculator, entity.expression, entity.result)
        insert(entity)
        pruneUnpinned(entity.calculator, keep)
    }
}

@Database(entities = [HistoryEntity::class], version = 1, exportSchema = true)
abstract class HistoryDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao

    companion object {
        fun create(context: Context): HistoryDatabase =
            Room.databaseBuilder(context, HistoryDatabase::class.java, "history.db").build()
    }
}

class RoomHistoryRepository(private val dao: HistoryDao) : HistoryRepository {

    override fun observe(calculator: Int, query: String): Flow<List<HistoryEntry>> =
        dao.observe(calculator, escapeLike(query.trim())).map { list -> list.map { it.toDomain() } }

    override fun observeCounts(): Flow<List<Int>> = dao.observeCounts().map { counts ->
        List(com.syes.mcal3.domain.settings.CALCULATOR_COUNT) { i -> counts.firstOrNull { it.calculator == i }?.count ?: 0 }
    }

    override suspend fun record(calculator: Int, expression: String, result: String, timestamp: Long) =
        dao.record(
            HistoryEntity(calculator = calculator, expression = expression, result = result, timestamp = timestamp),
            keep = HistoryRepository.LIMIT,
        )

    override suspend fun setPinned(id: Long, pinned: Boolean) = dao.setPinned(id, pinned)
    override suspend fun setNote(id: Long, note: String) = dao.setNote(id, note.trim())
    override suspend fun delete(id: Long) = dao.delete(id)
    override suspend fun restore(entry: HistoryEntry) = dao.upsert(
        HistoryEntity(entry.id, entry.calculator, entry.expression, entry.result, entry.timestamp, entry.pinned, entry.note),
    )
    override suspend fun clearUnpinned(calculator: Int) = dao.clearUnpinned(calculator)
    override suspend fun all(calculator: Int): List<HistoryEntry> = dao.all(calculator).map { it.toDomain() }

    private fun escapeLike(q: String) = q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

    private fun HistoryEntity.toDomain() = HistoryEntry(id, calculator, expression, result, timestamp, pinned, note)
}
