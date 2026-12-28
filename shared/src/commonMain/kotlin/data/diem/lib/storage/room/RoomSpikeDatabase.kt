package data.diem.lib.storage.room

import androidx.room3.ConstructedBy
import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import kotlinx.coroutines.flow.Flow

/**
 * Phase 0 Room 3.0 multiplatform spike entity.
 * Uses stable string status name (never ordinal) and ISO-8601 instant text.
 */
@Entity(tableName = "spike_records")
data class SpikeRecordEntity(
    @PrimaryKey val id: String,
    val title: String,
    val statusName: String,
    val createdAtIso: String,
)

@Dao
interface SpikeRecordDao {
    @Query("SELECT * FROM spike_records ORDER BY createdAtIso DESC")
    fun observeAll(): Flow<List<SpikeRecordEntity>>

    @Query("SELECT * FROM spike_records WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SpikeRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: SpikeRecordEntity)

    @Query("DELETE FROM spike_records WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(entities = [SpikeRecordEntity::class], version = 1, exportSchema = true)
@ConstructedBy(RoomSpikeDatabaseConstructor::class)
abstract class RoomSpikeDatabase : RoomDatabase() {
    abstract fun spikeDao(): SpikeRecordDao
}

@Suppress("NO_ACTUAL_FOR_EXPECT")
expect object RoomSpikeDatabaseConstructor : RoomDatabaseConstructor<RoomSpikeDatabase> {
    override fun initialize(): RoomSpikeDatabase
}
