package com.example.data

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

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val payloadJson: String,
    val updatedAt: Long
)

@Entity(tableName = "media_items")
data class MediaEntity(
    @PrimaryKey val id: String,
    val name: String,
    val uriOrPath: String,
    val type: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val createdAt: Long
)

@Entity(tableName = "exports")
data class ExportEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val projectTitle: String,
    val filePath: String,
    val aspectRatio: String,
    val quality: String,
    val durationSec: Float,
    val sizeBytes: Long,
    val hasAudio: Boolean,
    val createdAt: Long
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface MediaDao {
    @Query("SELECT * FROM media_items ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<MediaEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: MediaEntity)

    @Query("DELETE FROM media_items WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ExportDao {
    @Query("SELECT * FROM exports ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ExportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ExportEntity)

    @Query("DELETE FROM exports WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM exports")
    suspend fun clearAll()
}

@Database(
    entities = [ProjectEntity::class, MediaEntity::class, ExportEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ReelCraftDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun mediaDao(): MediaDao
    abstract fun exportDao(): ExportDao

    companion object {
        @Volatile
        private var INSTANCE: ReelCraftDatabase? = null

        fun getInstance(context: Context): ReelCraftDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ReelCraftDatabase::class.java,
                    "reelcraft_local.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
