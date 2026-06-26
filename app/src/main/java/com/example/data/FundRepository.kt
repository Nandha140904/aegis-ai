package com.example.data

import kotlinx.coroutines.flow.Flow

class FundRepository(private val dao: FundDao) {
    val allAgents: Flow<List<Agent>> = dao.getAllAgents()
    val activeTrades: Flow<List<ActiveTrade>> = dao.getActiveTrades()
    val historicalTrades: Flow<List<HistoricalTrade>> = dao.getHistoricalTrades()
    val fundCapitalFlow: Flow<FundCapital?> = dao.getFundCapitalFlow()

    suspend fun getFundCapital(): FundCapital? {
        return dao.getFundCapital()
    }

    suspend fun updateFundCapital(capital: FundCapital) {
        dao.insertFundCapital(capital)
    }

    suspend fun insertActiveTrade(trade: ActiveTrade): Long {
        return dao.insertActiveTrade(trade)
    }

    suspend fun deleteActiveTrade(id: Int) {
        dao.deleteActiveTrade(id)
    }

    suspend fun getActiveTradeById(id: Int): ActiveTrade? {
        return dao.getActiveTradeById(id)
    }

    suspend fun insertHistoricalTrade(trade: HistoricalTrade) {
        dao.insertHistoricalTrade(trade)
    }

    suspend fun updateAgent(agent: Agent) {
        dao.insertAgent(agent)
    }

    suspend fun getAgentById(id: String): Agent? {
        return dao.getAgentById(id)
    }

    // Helper to complete a trade
    suspend fun completeTrade(tradeId: Int, exitPrice: Double, status: String, debateSummary: String, journalEntry: String) {
        val active = dao.getActiveTradeById(tradeId) ?: return
        
        // Remove from active trades
        dao.deleteActiveTrade(tradeId)
        
        // Calculate profit loss
        // For LONG: Profit = positionSize * (exitPrice - entry)
        // For SHORT: Profit = positionSize * (entry - exitPrice)
        val diff = if (active.type == "LONG") exitPrice - active.entry else active.entry - exitPrice
        val profitLoss = active.positionSize * diff
        
        // Update capital
        val capital = dao.getFundCapital() ?: FundCapital(id = 1, totalCapital = 5000.0, cashReserve = 4000.0, emergencyFund = 1000.0, totalProfitLoss = 0.0)
        val newTotal = capital.totalCapital + profitLoss
        val newCash = capital.cashReserve + profitLoss + active.capitalRequested // refund requested capital + profit/loss
        
        val updatedCapital = FundCapital(
            id = 1,
            totalCapital = newTotal,
            cashReserve = newCash,
            emergencyFund = capital.emergencyFund,
            totalProfitLoss = capital.totalProfitLoss + profitLoss
        )
        dao.insertFundCapital(updatedCapital)

        // Generate agent impact metrics (XP, credits, reputation)
        // Find specialist agents related to this market (e.g. NIFTY or Crypto or BTC)
        // Let's identify the market to award updates to appropriate agents
        val agentImpactLogs = StringBuilder()
        
        // Retrieve key agents to update
        val primaryAgentId = getPrimaryAgentIdForMarket(active.market)
        val primaryAgent = dao.getAgentById(primaryAgentId)
        
        val isWin = status.startsWith("WIN")
        val xpGain = if (isWin) 100 else -50
        val repGain = if (isWin) 5 else -3
        val creditsGain = if (isWin) 15 else -10
        
        if (primaryAgent != null) {
            val updatedXp = (primaryAgent.xp + xpGain).coerceAtLeast(0)
            val updatedRep = (primaryAgent.reputation + repGain).coerceIn(0, 100)
            val updatedCredits = (primaryAgent.credits + creditsGain).coerceAtLeast(0)
            
            // Check rank promotions/demotions
            val newRank = calculateRankFromXp(updatedXp)
            
            val updatedPrimary = primaryAgent.copy(
                xp = updatedXp,
                reputation = updatedRep,
                credits = updatedCredits,
                rank = newRank,
                budget = primaryAgent.budget * (if (isWin) 1.1 else 0.9),
                salary = primaryAgent.salary * (if (isWin) 1.05 else 0.95)
            )
            dao.insertAgent(updatedPrimary)
            agentImpactLogs.append("${primaryAgent.name} Rank: $newRank, Rep: $updatedRep%, XP: $updatedXp (${if (isWin) "+" else ""}$xpGain). ")
        }
        
        // Let's also update core agents (CEO, CFO, CRO, CLO) with moderate gains/losses
        val coreAgentIds = listOf("CEO", "CFO", "CRO", "CLO")
        for (coreId in coreAgentIds) {
            val coreAgent = dao.getAgentById(coreId) ?: continue
            val coreXpGain = if (isWin) 50 else -20
            val coreRepGain = if (isWin) 2 else -1
            val updatedCore = coreAgent.copy(
                xp = (coreAgent.xp + coreXpGain).coerceAtLeast(0),
                reputation = (coreAgent.reputation + coreRepGain).coerceIn(0, 100),
                rank = calculateRankFromXp((coreAgent.xp + coreXpGain).coerceAtLeast(0))
            )
            dao.insertAgent(updatedCore)
        }

        // Add to historical trades
        val lessonsText = if (isWin) {
            "Maintained risk limits. Market structured aligned perfectly with trend analysis. SMC blocks held strong."
        } else {
            "Market expansion breached stop loss level. Emotional indicators were stable, but low liquidity on option chain caused slippage."
        }
        
        val historical = HistoricalTrade(
            market = active.market,
            type = active.type,
            entry = active.entry,
            stopLoss = active.stopLoss,
            target1 = active.target1,
            target2 = active.target2,
            target3 = active.target3,
            exitPrice = exitPrice,
            profitLoss = profitLoss,
            status = status,
            debateSummary = debateSummary,
            journalEntry = journalEntry,
            lessons = lessonsText,
            performanceImpact = agentImpactLogs.toString()
        )
        dao.insertHistoricalTrade(historical)
    }
    
    private fun getPrimaryAgentIdForMarket(market: String): String {
        val uppercase = market.uppercase()
        return when {
            uppercase.contains("NIFTY 50") || uppercase.contains("NIFTY") -> "NIFTY"
            uppercase.contains("BANKNIFTY") -> "BANKNIFTY"
            uppercase.contains("FINNIFTY") -> "FINNIFTY"
            uppercase.contains("BTC") -> "BTC"
            uppercase.contains("ETH") -> "ETH"
            uppercase.contains("CRYPTO") || uppercase.contains("SOL") || uppercase.contains("DOGE") -> "CRYPTO"
            uppercase.contains("FOREX") || uppercase.contains("EUR") || uppercase.contains("USD") -> "FOREX"
            else -> "SMC" // default specialist
        }
    }
    
    private fun calculateRankFromXp(xp: Int): String {
        return when {
            xp >= 100000 -> "Chief Market Strategist"
            xp >= 50000 -> "Division Director"
            xp >= 20000 -> "Portfolio Master"
            xp >= 15000 -> "Senior Agent"
            xp >= 10000 -> "Lead Trader"
            xp >= 5000 -> "Senior Trader"
            xp >= 3000 -> "Trader"
            xp >= 1000 -> "Junior Trader"
            else -> "Intern"
        }
    }
}
