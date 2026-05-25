package com.example.data.database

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

@Entity(tableName = "ludo_match_results")
data class LudoMatchResult(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val winnerName: String,
    val winnerColor: String,
    val playerCount: Int,
    val totalTurns: Int,
    val durationSeconds: Long,
    val timestamp: Long = System.currentTimeMillis()
)

@Dao
interface LudoMatchResultDao {
    @Query("SELECT * FROM ludo_match_results ORDER BY timestamp DESC")
    fun getAllHistory(): Flow<List<LudoMatchResult>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMatchResult(result: LudoMatchResult)

    @Query("DELETE FROM ludo_match_results")
    suspend fun clearAllHistory()
}

@Database(entities = [LudoMatchResult::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun matchResultDao(): LudoMatchResultDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "ludo_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

class LudoRepository(private val dao: LudoMatchResultDao) {
    val allHistory: Flow<List<LudoMatchResult>> = dao.getAllHistory()

    suspend fun insertResult(result: LudoMatchResult) {
        dao.insertMatchResult(result)
    }

    suspend fun clearHistory() {
        dao.clearAllHistory()
    }
}
