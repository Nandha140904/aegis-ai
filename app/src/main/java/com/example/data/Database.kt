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
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@Entity(tableName = "agents")
data class Agent(
    @PrimaryKey val id: String,
    val name: String,
    val type: String, // "CORE" or "SPECIALIST"
    val walletBalance: Double,
    val budget: Double,
    val salary: Double,
    val credits: Int,
    val xp: Int,
    val reputation: Int,
    val rank: String, // "Intern", "Junior Trader", "Trader", "Senior Trader", "Lead Trader", "Portfolio Manager", "Division Head", "Chief Strategist"
    val isActive: Boolean = true,
    val description: String
)

@Entity(tableName = "active_trades")
data class ActiveTrade(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val market: String,
    val type: String, // "LONG", "SHORT"
    val entry: Double,
    val stopLoss: Double,
    val target1: Double,
    val target2: Double,
    val target3: Double,
    val currentPrice: Double,
    val positionSize: Double,
    val capitalRequested: Double,
    val status: String = "ACTIVE", // "ACTIVE", "COMPLETED"
    val trend: String,
    val expectedValue: Double,
    val confidence: Int,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "historical_trades")
data class HistoricalTrade(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val market: String,
    val type: String,
    val entry: Double,
    val stopLoss: Double,
    val target1: Double,
    val target2: Double,
    val target3: Double,
    val exitPrice: Double,
    val profitLoss: Double,
    val status: String, // "WIN_T1", "WIN_T2", "WIN_T3", "LOSS", "CLOSED"
    val debateSummary: String,
    val journalEntry: String,
    val lessons: String,
    val performanceImpact: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "fund_capital")
data class FundCapital(
    @PrimaryKey val id: Int = 1,
    val totalCapital: Double,
    val cashReserve: Double,
    val emergencyFund: Double,
    val totalProfitLoss: Double
)

@Dao
interface FundDao {
    // Agents
    @Query("SELECT * FROM agents")
    fun getAllAgents(): Flow<List<Agent>>

    @Query("SELECT * FROM agents WHERE id = :id LIMIT 1")
    suspend fun getAgentById(id: String): Agent?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAgents(agents: List<Agent>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAgent(agent: Agent)

    // Active Trades
    @Query("SELECT * FROM active_trades WHERE status = 'ACTIVE' ORDER BY timestamp DESC")
    fun getActiveTrades(): Flow<List<ActiveTrade>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActiveTrade(trade: ActiveTrade): Long

    @Query("DELETE FROM active_trades WHERE id = :id")
    suspend fun deleteActiveTrade(id: Int)

    @Query("SELECT * FROM active_trades WHERE id = :id LIMIT 1")
    suspend fun getActiveTradeById(id: Int): ActiveTrade?

    // Historical Trades
    @Query("SELECT * FROM historical_trades ORDER BY timestamp DESC")
    fun getHistoricalTrades(): Flow<List<HistoricalTrade>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistoricalTrade(trade: HistoricalTrade)

    // Capital
    @Query("SELECT * FROM fund_capital WHERE id = 1 LIMIT 1")
    fun getFundCapitalFlow(): Flow<FundCapital?>

    @Query("SELECT * FROM fund_capital WHERE id = 1 LIMIT 1")
    suspend fun getFundCapital(): FundCapital?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFundCapital(capital: FundCapital)
}

@Database(entities = [Agent::class, ActiveTrade::class, HistoricalTrade::class, FundCapital::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun fundDao(): FundDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "aegis_fund_db"
                )
                .addCallback(object : RoomDatabase.Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        // Prepopulate default data
                        CoroutineScope(Dispatchers.IO).launch {
                            val dao = getDatabase(context).fundDao()
                            
                            // Initialize capital
                            dao.insertFundCapital(FundCapital(
                                id = 1,
                                totalCapital = 5000.0,
                                cashReserve = 4000.0,
                                emergencyFund = 1000.0,
                                totalProfitLoss = 0.0
                            ))

                            // Initial core agents
                            val coreAgents = listOf(
                                Agent("CEO", "Aegis", "CORE", 1500.0, 5000.0, 500.0, 100, 5000, 99, "Chief Strategist", true, "Final approval. Resolves disagreements, allocates budgets, demotes/promotes specialists."),
                                Agent("CFO", "Treasury", "CORE", 1000.0, 5000.0, 400.0, 80, 4000, 95, "Division Head", true, "Owns all capital, evaluates funding requests, controls budgets, tracks profit/loss, blocks excessive exposure."),
                                Agent("CRO", "Risk", "CORE", 800.0, 2000.0, 400.0, 90, 4200, 98, "Division Head", true, "Absolute authority over risk. Can veto any trade, calculates Position Size, Max Drawdown, EV, and Risk/Reward."),
                                Agent("CLO", "Learning", "CORE", 500.0, 1000.0, 350.0, 70, 3500, 92, "Portfolio Manager", true, "Reviews completed trades, updates agent reputations, reputations, salary and budget modifiers."),
                                Agent("CTO", "Tech Status", "CORE", 600.0, 1500.0, 350.0, 75, 3800, 94, "Portfolio Manager", true, "Monitors system health, system latencies, API statuses, and data qualities."),
                                Agent("COMPLIANCE", "Compliance", "CORE", 500.0, 1000.0, 350.0, 70, 3400, 91, "Portfolio Manager", true, "Ensures trades follow internal regulations. Prevents emotional trading and rule violations.")
                            )
                            dao.insertAgents(coreAgents)

                            // Initial market specialists
                            val specialistAgents = listOf(
                                Agent("NIFTY", "NIFTY Agent", "SPECIALIST", 200.0, 500.0, 150.0, 20, 1200, 78, "Trader", true, "NIFTY Index specialist. Focuses on Indian market indices & macro trends."),
                                Agent("BANKNIFTY", "BANKNIFTY Agent", "SPECIALIST", 200.0, 500.0, 150.0, 25, 1400, 81, "Trader", true, "BANKNIFTY Index specialist. Focuses on banking stocks and financial sector indicators."),
                                Agent("FINNIFTY", "FINNIFTY Agent", "SPECIALIST", 100.0, 300.0, 100.0, 15, 800, 70, "Junior Trader", true, "Financial Services specialist. Focuses on institutional credit & derivative chains."),
                                Agent("CRYPTO", "Crypto Agent", "SPECIALIST", 250.0, 600.0, 160.0, 30, 1500, 75, "Trader", true, "Cross-chain & altcoin liquidity analyst. Monitors global decentralized asset trends."),
                                Agent("BTC", "BTC Specialist", "SPECIALIST", 400.0, 1000.0, 200.0, 40, 2400, 88, "Senior Trader", true, "Bitcoin market leader. Analyzes high-timeframe trends, ETF inflows, and macro correlations."),
                                Agent("ETH", "ETH Specialist", "SPECIALIST", 300.0, 800.0, 180.0, 35, 1800, 82, "Trader", true, "Ethereum specialist. Monitors gas metrics, DeFi activity, and smart contract volumes."),
                                Agent("FOREX", "Forex Specialist", "SPECIALIST", 200.0, 500.0, 140.0, 20, 1100, 76, "Trader", true, "Fiat currencies and global FX pair trading. Analyzes interest rate spreads."),
                                Agent("COMMODITY", "Commodity Specialist", "SPECIALIST", 200.0, 500.0, 150.0, 25, 1300, 80, "Trader", true, "Precious metals and energy specialist. Focused on Gold, Silver, and Brent Crude."),
                                Agent("SENTIMENT", "Sentiment Agent", "SPECIALIST", 120.0, 300.0, 110.0, 18, 950, 72, "Junior Trader", true, "Monitors social sentiment, Fear & Greed indices, news momentum, and retail hype."),
                                Agent("VOLUME", "Volume Agent", "SPECIALIST", 180.0, 400.0, 140.0, 22, 1250, 79, "Trader", true, "Volume profile, order flow, and cumulative delta specialist."),
                                Agent("SMC", "SMC Agent", "SPECIALIST", 350.0, 800.0, 190.0, 38, 2100, 86, "Senior Trader", true, "Smart Money Concepts. Analyzes order blocks, liquidity pools, and market structure break levels."),
                                Agent("OPTIONCHAIN", "Option Chain Agent", "SPECIALIST", 380.0, 900.0, 190.0, 39, 2300, 89, "Senior Trader", true, "Analyzes options Open Interest, Put-Call Ratio (PCR), and Max Pain nodes.")
                            )
                            dao.insertAgents(specialistAgents)
                        }
                    }
                })
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
