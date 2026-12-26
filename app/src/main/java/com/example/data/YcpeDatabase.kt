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

@Entity(tableName = "worlds")
data class WorldEntity(
    @PrimaryKey val id: String,
    val name: String,
    val seed: String,
    val gameMode: String,
    val difficulty: String,
    val commandsEnabled: Boolean,
    val template: String,
    val lastPlayedEpochMs: Long,
    val sizeMb: Float,
    val dayCount: Int,
    val isDay: Boolean,
    val playerX: Float,
    val playerY: Float,
    val playerZ: Float,
    val playerYaw: Float,
    val playerPitch: Float,
    val health: Int,
    val hunger: Int,
    val modifiedBlocksRaw: String
)

@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey val id: Int = 1,
    val soundEnabled: Boolean,
    val renderDistance: Int,
    val touchSensitivity: Float,
    val showCoordinates: Boolean,
    val autoJump: Boolean
)

@Dao
interface WorldDao {
    @Query("SELECT * FROM worlds ORDER BY lastPlayedEpochMs DESC")
    fun observeAllWorlds(): Flow<List<WorldEntity>>

    @Query("SELECT COUNT(*) FROM worlds")
    suspend fun countWorlds(): Int

    @Query("SELECT * FROM worlds WHERE id = :id LIMIT 1")
    suspend fun getWorldById(id: String): WorldEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorld(world: WorldEntity)

    @Query("DELETE FROM worlds WHERE id = :id")
    suspend fun deleteWorld(id: String)
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM settings WHERE id = 1 LIMIT 1")
    fun observeSettings(): Flow<SettingsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: SettingsEntity)
}

@Database(
    entities = [WorldEntity::class, SettingsEntity::class],
    version = 1,
    exportSchema = false
)
abstract class YcpeDatabase : RoomDatabase() {
    abstract fun worldDao(): WorldDao
    abstract fun settingsDao(): SettingsDao

    companion object {
        @Volatile
        private var INSTANCE: YcpeDatabase? = null

        fun getInstance(context: Context): YcpeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    YcpeDatabase::class.java,
                    "ycpe_worlds.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
