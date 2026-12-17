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
import androidx.room.Transaction
import com.example.model.Candle
import com.example.model.SafetyFilterResult
import kotlinx.coroutines.flow.Flow
import kotlin.math.max
import kotlin.math.min

/**
 * Data Layer SQLite storage for live market candles fetched from Deriv / TwelveData.
 */
@Entity(tableName = "central_candles")
data class StoredCandleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val symbol: String,
    val timeframe: String,
    val datetime: String,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
    val barIndex: Int,
    val fetchedAtMillis: Long = System.currentTimeMillis()
)

/**
 * Analysis & Decision Layer SQLite snapshots (indicators, 4 boosters, 8 filters, BUY/SELL/WAIT).
 */
@Entity(tableName = "central_analysis_snapshots")
data class AnalysisSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val symbol: String,
    val timeframe: String,
    val sourceBadge: String,
    val currentPrice: Double,
    val rsi14: Double,
    val macdLine: Double,
    val macdSignal: Double,
    val macdHistogram: Double,
    val adx14: Double,
    val ema20: Double,
    val ema50: Double,
    val ema200: Double,
    val atr14: Double,
    val whaleDetected: Boolean,
    val institutionalLiquidityDelta: Int,
    val timeframeAlignmentDelta: Int,
    val momentumDelta: Int,
    val marketPulseDelta: Int,
    val passedFiltersCount: Int,
    val totalFiltersCount: Int,
    val weightedConfidencePercent: Int,
    val decision: String,
    val decisionReasonArabic: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

/**
 * Learning Layer SQLite storage: dynamically evolving weights for the 8 Decision Layer filters.
 */
@Entity(tableName = "central_filter_weights")
data class FilterWeightEntity(
    @PrimaryKey val filterId: Int,
    val nameArabic: String,
    val weight: Double = 1.0,
    val winsCount: Int = 0,
    val lossesCount: Int = 0,
    val lastUpdatedMillis: Long = System.currentTimeMillis()
)

/**
 * Hive Mind & Inside Candle Control SQLite audit log (Sole Source of Truth history).
 */
@Entity(tableName = "hive_mind_decisions")
data class HiveMindDecisionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val symbol: String,
    val timeframe: String,
    val buyVotes: Int,
    val sellVotes: Int,
    val waitVotes: Int,
    val hasConflict: Boolean,
    val confidencePercent: Int,
    val candleScore: Int,
    val candleGateBlocked: Boolean,
    val decision: String,
    val reasonArabic: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface CentralEngineDao {
    @Query("SELECT * FROM central_candles WHERE symbol = :symbol AND timeframe = :timeframe ORDER BY barIndex ASC")
    suspend fun getCandlesForSymbolTimeframe(symbol: String, timeframe: String): List<StoredCandleEntity>

    @Query("SELECT COUNT(*) FROM central_candles")
    fun observeTotalStoredCandlesCount(): Flow<Int>

    @Query("DELETE FROM central_candles WHERE symbol = :symbol AND timeframe = :timeframe")
    suspend fun deleteCandlesForSymbolTimeframe(symbol: String, timeframe: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCandles(candles: List<StoredCandleEntity>)

    @Transaction
    suspend fun replaceCandlesForSymbolTimeframe(
        symbol: String,
        timeframe: String,
        candles: List<StoredCandleEntity>
    ) {
        deleteCandlesForSymbolTimeframe(symbol, timeframe)
        if (candles.isNotEmpty()) {
            insertCandles(candles)
        }
    }

    @Query("SELECT * FROM central_analysis_snapshots ORDER BY createdAtMillis DESC LIMIT 1")
    fun observeLatestAnalysis(): Flow<AnalysisSnapshotEntity?>

    @Query("SELECT * FROM central_analysis_snapshots ORDER BY createdAtMillis DESC LIMIT :limit")
    fun observeRecentAnalyses(limit: Int = 25): Flow<List<AnalysisSnapshotEntity>>

    @Query("SELECT * FROM central_analysis_snapshots ORDER BY createdAtMillis DESC LIMIT :limit")
    suspend fun getRecentAnalysesOnce(limit: Int = 25): List<AnalysisSnapshotEntity>

    @Query("SELECT COUNT(*) FROM central_analysis_snapshots")
    fun observeAnalysisCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnalysisSnapshot(snapshot: AnalysisSnapshotEntity): Long

    @Query("DELETE FROM central_analysis_snapshots WHERE id NOT IN (SELECT id FROM central_analysis_snapshots ORDER BY createdAtMillis DESC LIMIT 120)")
    suspend fun pruneOldAnalyses()

    @Query("SELECT * FROM central_filter_weights ORDER BY filterId ASC")
    fun observeFilterWeights(): Flow<List<FilterWeightEntity>>

    @Query("SELECT * FROM central_filter_weights ORDER BY filterId ASC")
    suspend fun getFilterWeightsOnce(): List<FilterWeightEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFilterWeights(weights: List<FilterWeightEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHiveMindDecision(decision: HiveMindDecisionEntity): Long

    @Query("SELECT * FROM hive_mind_decisions ORDER BY createdAtMillis DESC LIMIT 1")
    fun observeLatestHiveMindDecision(): Flow<HiveMindDecisionEntity?>

    @Query("SELECT * FROM hive_mind_decisions ORDER BY createdAtMillis DESC LIMIT :limit")
    suspend fun getRecentHiveMindDecisionsOnce(limit: Int = 25): List<HiveMindDecisionEntity>
}

@Database(
    entities = [
        StoredCandleEntity::class,
        AnalysisSnapshotEntity::class,
        FilterWeightEntity::class,
        HiveMindDecisionEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class CentralEngineDatabase : RoomDatabase() {
    abstract fun centralEngineDao(): CentralEngineDao

    companion object {
        @Volatile
        private var instance: CentralEngineDatabase? = null

        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `hive_mind_decisions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `symbol` TEXT NOT NULL,
                        `timeframe` TEXT NOT NULL,
                        `buyVotes` INTEGER NOT NULL,
                        `sellVotes` INTEGER NOT NULL,
                        `waitVotes` INTEGER NOT NULL,
                        `hasConflict` INTEGER NOT NULL,
                        `confidencePercent` INTEGER NOT NULL,
                        `candleScore` INTEGER NOT NULL,
                        `candleGateBlocked` INTEGER NOT NULL,
                        `decision` TEXT NOT NULL,
                        `reasonArabic` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): CentralEngineDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    CentralEngineDatabase::class.java,
                    "central_engine.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}

class CentralEngineRepository(private val dao: CentralEngineDao) {

    val latestAnalysis: Flow<AnalysisSnapshotEntity?> = dao.observeLatestAnalysis()
    val recentAnalyses: Flow<List<AnalysisSnapshotEntity>> = dao.observeRecentAnalyses(25)
    val latestHiveMindDecision: Flow<HiveMindDecisionEntity?> = dao.observeLatestHiveMindDecision()
    val totalCandlesCount: Flow<Int> = dao.observeTotalStoredCandlesCount()
    val analysisCount: Flow<Int> = dao.observeAnalysisCount()
    val filterWeights: Flow<List<FilterWeightEntity>> = dao.observeFilterWeights()

    suspend fun saveCandles(symbol: String, timeframe: String, candles: List<Candle>) {
        if (candles.isEmpty()) return
        val now = System.currentTimeMillis()
        val trimmed = candles.takeLast(120)
        val entities = trimmed.mapIndexed { idx, c ->
            StoredCandleEntity(
                symbol = symbol,
                timeframe = timeframe,
                datetime = c.datetime,
                open = c.open,
                high = c.high,
                low = c.low,
                close = c.close,
                volume = c.volume,
                barIndex = idx,
                fetchedAtMillis = now
            )
        }
        dao.replaceCandlesForSymbolTimeframe(symbol, timeframe, entities)
    }

    suspend fun loadCachedCandles(symbol: String, timeframe: String): List<Candle> {
        return dao.getCandlesForSymbolTimeframe(symbol, timeframe).map { entity ->
            Candle(
                datetime = entity.datetime,
                open = entity.open,
                high = entity.high,
                low = entity.low,
                close = entity.close,
                volume = entity.volume
            )
        }
    }

    suspend fun saveAnalysisSnapshot(snapshot: AnalysisSnapshotEntity): Long {
        val id = dao.insertAnalysisSnapshot(snapshot)
        dao.pruneOldAnalyses()
        return id
    }

    suspend fun getRecentAnalysesOnce(limit: Int = 25): List<AnalysisSnapshotEntity> {
        return dao.getRecentAnalysesOnce(limit)
    }

    suspend fun saveHiveMindDecision(decision: HiveMindDecisionEntity): Long {
        return dao.insertHiveMindDecision(decision)
    }

    suspend fun getRecentHiveMindDecisionsOnce(limit: Int = 25): List<HiveMindDecisionEntity> {
        return dao.getRecentHiveMindDecisionsOnce(limit)
    }

    suspend fun ensureDefaultFilterWeights(): List<FilterWeightEntity> {
        val existing = dao.getFilterWeightsOnce()
        if (existing.size == 8) return existing
        val now = System.currentTimeMillis()
        val defaults = DEFAULT_EIGHT_FILTER_NAMES.map { (id, name) ->
            existing.firstOrNull { it.filterId == id } ?: FilterWeightEntity(
                filterId = id,
                nameArabic = name,
                weight = 1.0,
                winsCount = 0,
                lossesCount = 0,
                lastUpdatedMillis = now
            )
        }
        dao.upsertFilterWeights(defaults)
        return defaults
    }

    suspend fun getFilterWeightMap(): Map<Int, Double> {
        return ensureDefaultFilterWeights().associate { it.filterId to it.weight }
    }

    /**
     * Self-evolving Learning Layer:
     * Updates the 8 filter weights in SQLite after each settled trade outcome.
     * - WIN: reinforces passed filters (+0.06, max 2.0)
     * - LOSS: penalizes filters that approved the losing trade (-0.08, min 0.4)
     *         and rewards filters that caught/warned against it (+0.04, max 2.0)
     */
    suspend fun evolveFilterWeightsAfterTrade(
        isWin: Boolean,
        filterResults: List<SafetyFilterResult>
    ): List<FilterWeightEntity> {
        val current = ensureDefaultFilterWeights().associateBy { it.filterId }.toMutableMap()
        val resultById = filterResults.associateBy { it.id }
        val now = System.currentTimeMillis()

        val updated = (1..8).map { id ->
            val prev = current[id] ?: FilterWeightEntity(
                filterId = id,
                nameArabic = DEFAULT_EIGHT_FILTER_NAMES[id] ?: "فلتر $id"
            )
            val eval = resultById[id]
            val nextWeight: Double
            val nextWins: Int
            val nextLosses: Int

            if (eval == null) {
                nextWeight = if (isWin) min(2.0, prev.weight + 0.02) else max(0.4, prev.weight - 0.02)
                nextWins = prev.winsCount + if (isWin) 1 else 0
                nextLosses = prev.lossesCount + if (isWin) 0 else 1
            } else if (isWin) {
                nextWeight = if (eval.passed) min(2.0, prev.weight + 0.06) else prev.weight
                nextWins = prev.winsCount + if (eval.passed) 1 else 0
                nextLosses = prev.lossesCount
            } else {
                nextWeight = if (eval.passed) {
                    max(0.4, prev.weight - 0.08)
                } else {
                    // Filter rightly rejected/warned against a losing trade -> raise its authority
                    min(2.0, prev.weight + 0.04)
                }
                nextWins = prev.winsCount
                nextLosses = prev.lossesCount + if (eval.passed) 1 else 0
            }

            prev.copy(
                nameArabic = eval?.nameArabic ?: prev.nameArabic,
                weight = ((nextWeight * 100.0).toInt() / 100.0).coerceIn(0.4, 2.0),
                winsCount = nextWins,
                lossesCount = nextLosses,
                lastUpdatedMillis = now
            )
        }

        dao.upsertFilterWeights(updated)
        return updated
    }

    companion object {
        val DEFAULT_EIGHT_FILTER_NAMES: Map<Int, String> = mapOf(
            1 to "ماسح الاختراق الكاذب",
            2 to "صائد السيولة (الذيل)",
            3 to "شمعة الاتجاه",
            4 to "جلسة لندن / نيويورك",
            5 to "العائد للمخاطرة ≥ 1:1.5",
            6 to "السيولة المؤسسية وبلوك الأوامر",
            7 to "توافق الفريمات (5m / 15m / 1h)",
            8 to "زخم 3 شموع ونبض السوق"
        )
    }
}
