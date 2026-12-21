package com.example.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "match_records")
data class MatchRecordEntity(
    @androidx.room.PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val playerCount: Int,
    val botDifficulty: String,
    val wasSafe: Boolean,
    val wasBhabhi: Boolean,
    val finishRank: Int,
    val thullasGiven: Int,
    val cardsPickedUp: Int,
    val xpEarned: Int,
    val coinsEarned: Int
)

@Dao
interface MatchRecordDao {
    @Query("SELECT * FROM match_records ORDER BY timestampMs DESC LIMIT 50")
    fun observeRecentMatches(): Flow<List<MatchRecordEntity>>

    @Insert
    suspend fun insert(record: MatchRecordEntity)

    @Query("DELETE FROM match_records")
    suspend fun clearAll()
}

@Database(entities = [MatchRecordEntity::class], version = 1, exportSchema = false)
abstract class ThullaDatabase : RoomDatabase() {
    abstract fun matchRecordDao(): MatchRecordDao
}
