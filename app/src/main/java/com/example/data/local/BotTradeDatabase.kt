package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

enum class BotAgentType(
    val arabicTitle: String,
    val englishTitle: String,
    val timeframeLabel: String,
    val durationMinutes: Int
) {
    SCALPER("الوكيل 1 • السكالبر", "Agent 1: The Scalper", "5m", 5),
    SWING("الوكيل 2 • متداول السوينغ", "Agent 2: The Swing Trader", "15m", 15)
}

enum class DerivAccountMode(val arabicLabel: String) {
    DEMO("تجريبي (Demo)"),
    LIVE("حقيقي (Live)")
}

enum class BotTradeStatus(val arabicLabel: String) {
    OPEN("مفتوحة"),
    WIN("ربح ✅"),
    LOSS("خسارة ❌"),
    ERROR("تعذر التنفيذ")
}

@Entity(tableName = "bot_trades")
data class BotTradeEntity(
    @androidx.room.PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val agentType: String,
    val accountMode: String,
    val symbol: String,
    val derivSymbol: String,
    val timeframe: String,
    val contractType: String,
    val stakeUsd: Double,
    val payoutUsd: Double,
    val entryPrice: Double,
    val exitPrice: Double? = null,
    val pnlUsd: Double = 0.0,
    val status: String,
    val contractId: String = "",
    val filterSummary: String = "",
    val openedAtMillis: Long = System.currentTimeMillis(),
    val closedAtMillis: Long? = null
)

@Dao
interface BotTradeDao {
    @Query("SELECT * FROM bot_trades ORDER BY openedAtMillis DESC")
    fun getAllTrades(): Flow<List<BotTradeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrade(trade: BotTradeEntity): Long

    @Update
    suspend fun updateTrade(trade: BotTradeEntity)

    @Query("DELETE FROM bot_trades")
    suspend fun clearAllTrades()
}

@Database(entities = [BotTradeEntity::class], version = 1, exportSchema = false)
abstract class BotTradeDatabase : RoomDatabase() {
    abstract fun botTradeDao(): BotTradeDao

    companion object {
        @Volatile
        private var instance: BotTradeDatabase? = null

        fun getInstance(context: Context): BotTradeDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    BotTradeDatabase::class.java,
                    "multi_agent_bot.db"
                ).build().also { instance = it }
            }
        }
    }
}

class BotTradeRepository(private val dao: BotTradeDao) {
    val allTrades: Flow<List<BotTradeEntity>> = dao.getAllTrades()

    suspend fun insert(trade: BotTradeEntity): Long = dao.insertTrade(trade)

    suspend fun update(trade: BotTradeEntity) = dao.updateTrade(trade)

    suspend fun clearAll() = dao.clearAllTrades()
}
