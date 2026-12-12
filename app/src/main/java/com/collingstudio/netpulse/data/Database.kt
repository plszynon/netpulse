package com.collingstudio.netpulse.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "speed_tests")
data class SpeedTestEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val downloadMbps: Double,
    val uploadMbps: Double,
    val pingMs: Double,
    val jitterMs: Double,
    val packetLossPercent: Double,
    val connectionType: String,
    val server: String,
    val durationMs: Long,
)

@Dao
interface SpeedTestDao {
    @Insert
    suspend fun insert(entity: SpeedTestEntity): Long

    @Query("SELECT * FROM speed_tests ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<SpeedTestEntity>>

    @Query("SELECT * FROM speed_tests ORDER BY timestamp DESC LIMIT 1")
    fun observeLatest(): Flow<SpeedTestEntity?>

    @Query("SELECT * FROM speed_tests ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatest(): SpeedTestEntity?

    @Query("SELECT * FROM speed_tests WHERE id = :id")
    suspend fun getById(id: Long): SpeedTestEntity?

    @Query("DELETE FROM speed_tests WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM speed_tests")
    suspend fun deleteAll()
}

@Database(entities = [SpeedTestEntity::class], version = 1, exportSchema = false)
abstract class NetPulseDatabase : RoomDatabase() {
    abstract fun speedTestDao(): SpeedTestDao
}
