package com.qalstudio.app.data.local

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
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "sermon_drafts", indices = [Index("updatedAt")])
data class SermonDraftEntity(
    @PrimaryKey val id: String,
    val title: String,
    val passage: String,
    val outline: String,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "audio_recordings", indices = [Index("createdAt")])
data class AudioRecordingEntity(
    @PrimaryKey val id: String,
    val title: String,
    val filePath: String,
    val durationMs: Long,
    val createdAt: Long,
    val recoveryState: String = "complete"
)

@Dao
interface SermonDao {
    @Query("SELECT * FROM sermon_drafts ORDER BY updatedAt DESC")
    fun observeDrafts(): Flow<List<SermonDraftEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(draft: SermonDraftEntity)

    @Query("DELETE FROM sermon_drafts WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface AudioRecordingDao {
    @Query("SELECT * FROM audio_recordings ORDER BY createdAt DESC")
    fun observeRecordings(): Flow<List<AudioRecordingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(recording: AudioRecordingEntity)
}

@Database(
    entities = [SermonDraftEntity::class, AudioRecordingEntity::class],
    version = 1,
    exportSchema = true
)
abstract class QalDatabase : RoomDatabase() {
    abstract fun sermonDao(): SermonDao
    abstract fun audioRecordingDao(): AudioRecordingDao

    companion object {
        @Volatile private var instance: QalDatabase? = null

        fun get(context: Context): QalDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                QalDatabase::class.java,
                "qal-studio.db"
            ).build().also { instance = it }
        }
    }
}