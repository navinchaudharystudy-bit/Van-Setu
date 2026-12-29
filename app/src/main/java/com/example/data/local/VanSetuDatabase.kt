package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "field_registers_cache")
data class FieldRegisterEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val officerName: String,
    val registerType: String,
    val title: String,
    val notes: String,
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Double,
    val beat: String,
    val round: String,
    val range: String,
    val division: String,
    val circle: String,
    val state: String,
    val status: String,
    val matrixSummary: String,
    val customFieldsJson: String,
    val updatedAtMillis: Long,
    val pendingSync: Boolean = false
)

@Entity(tableName = "patrol_tracks_cache")
data class PatrolTrackEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val officerName: String,
    val title: String,
    val mode: String,
    val distanceMeters: Double,
    val durationSeconds: Long,
    val pointsJson: String,
    val beat: String,
    val updatedAtMillis: Long,
    val pendingSync: Boolean = false
)

@Entity(tableName = "operational_records_cache")
data class OperationalRecordEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val module: String,
    val title: String,
    val subtitle: String,
    val status: String,
    val payloadJson: String,
    val beat: String,
    val latitude: Double,
    val longitude: Double,
    val updatedAtMillis: Long,
    val pendingSync: Boolean = false
)

@Dao
interface VanSetuDao {
    @Query("SELECT * FROM field_registers_cache ORDER BY updatedAtMillis DESC")
    fun observeRegisters(): Flow<List<FieldRegisterEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRegisters(items: List<FieldRegisterEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRegister(item: FieldRegisterEntity)

    @Query("DELETE FROM field_registers_cache WHERE id = :id")
    suspend fun deleteRegister(id: String)

    @Query("SELECT * FROM patrol_tracks_cache ORDER BY updatedAtMillis DESC")
    fun observeTracks(): Flow<List<PatrolTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTracks(items: List<PatrolTrackEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrack(item: PatrolTrackEntity)

    @Query("SELECT * FROM operational_records_cache WHERE module = :module ORDER BY updatedAtMillis DESC")
    fun observeByModule(module: String): Flow<List<OperationalRecordEntity>>

    @Query("SELECT * FROM operational_records_cache ORDER BY updatedAtMillis DESC")
    fun observeAllOperational(): Flow<List<OperationalRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOperational(items: List<OperationalRecordEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSingleOperational(item: OperationalRecordEntity)

    @Query("DELETE FROM operational_records_cache WHERE id = :id")
    suspend fun deleteOperational(id: String)

    @Query("DELETE FROM field_registers_cache")
    suspend fun clearRegisters()

    @Query("DELETE FROM patrol_tracks_cache")
    suspend fun clearTracks()

    @Query("DELETE FROM operational_records_cache")
    suspend fun clearOperational()
}

@Database(
    entities = [
        FieldRegisterEntity::class,
        PatrolTrackEntity::class,
        OperationalRecordEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class VanSetuDatabase : RoomDatabase() {
    abstract fun vanSetuDao(): VanSetuDao

    companion object {
        @Volatile
        private var INSTANCE: VanSetuDatabase? = null

        fun getInstance(context: Context): VanSetuDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VanSetuDatabase::class.java,
                    "van_setu_offline.db"
                ).fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
