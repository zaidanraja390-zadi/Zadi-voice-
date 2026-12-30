package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "command_history")
data class CommandHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rawCommand: String,
    val actionSummary: String,
    val responseMessage: String,
    val languageCode: String,
    val succeeded: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_shortcuts")
data class CustomShortcutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val triggerPhrase: String,
    /** Encoded step sequence: lines of `key|param` */
    val stepsEncoded: String,
    val enabled: Boolean = true,
    val requireConfirmation: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "favorite_contacts")
data class FavoriteContactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val alias: String,
    val displayName: String,
    val phoneNumber: String
)

data class ShortcutStep(
    val templateKey: String,
    val param: String = ""
) {
    fun toEncoded(): String = "$templateKey|${param.replace("|", " ").replace("\n", " ").trim()}"

    companion object {
        fun decodeAll(encoded: String): List<ShortcutStep> =
            encoded.lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .map { line ->
                    val parts = line.split("|", limit = 2)
                    ShortcutStep(
                        templateKey = parts[0].trim(),
                        param = parts.getOrNull(1)?.trim().orEmpty()
                    )
                }

        fun encodeAll(steps: List<ShortcutStep>): String =
            steps.joinToString("\n") { it.toEncoded() }
    }
}

@Dao
interface CommandHistoryDao {
    @Query("SELECT * FROM command_history ORDER BY timestamp DESC LIMIT 200")
    fun observeAll(): Flow<List<CommandHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: CommandHistoryEntity): Long

    @Query("DELETE FROM command_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM command_history")
    suspend fun clearAll()
}

@Dao
interface CustomShortcutDao {
    @Query("SELECT * FROM custom_shortcuts ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<CustomShortcutEntity>>

    @Query("SELECT * FROM custom_shortcuts WHERE enabled = 1")
    suspend fun getEnabledShortcuts(): List<CustomShortcutEntity>

    @Query("SELECT COUNT(*) FROM custom_shortcuts")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(shortcut: CustomShortcutEntity): Long

    @Update
    suspend fun update(shortcut: CustomShortcutEntity)

    @Delete
    suspend fun delete(shortcut: CustomShortcutEntity)
}

@Dao
interface FavoriteContactDao {
    @Query("SELECT * FROM favorite_contacts ORDER BY alias ASC")
    fun observeAll(): Flow<List<FavoriteContactEntity>>

    @Query("SELECT * FROM favorite_contacts")
    suspend fun getAll(): List<FavoriteContactEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(contact: FavoriteContactEntity): Long

    @Delete
    suspend fun delete(contact: FavoriteContactEntity)
}

@Database(
    entities = [
        CommandHistoryEntity::class,
        CustomShortcutEntity::class,
        FavoriteContactEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ZadiDatabase : RoomDatabase() {
    abstract fun commandHistoryDao(): CommandHistoryDao
    abstract fun customShortcutDao(): CustomShortcutDao
    abstract fun favoriteContactDao(): FavoriteContactDao

    companion object {
        @Volatile
        private var INSTANCE: ZadiDatabase? = null

        fun getInstance(context: Context): ZadiDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZadiDatabase::class.java,
                    "zadi_voice_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
