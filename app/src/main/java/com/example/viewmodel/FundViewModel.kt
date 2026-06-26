package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ActiveTrade
import com.example.data.Agent
import com.example.data.FundCapital
import com.example.data.FundRepository
import com.example.data.HistoricalTrade
import com.example.api.GeminiApiManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.random.Random

class FundViewModel(private val repository: FundRepository) : ViewModel() {

    private val apiManager = GeminiApiManager()

    val agents: StateFlow<List<Agent>> = repository.allAgents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeTrades: StateFlow<List<ActiveTrade>> = repository.activeTrades
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val historicalTrades: StateFlow<List<HistoricalTrade>> = repository.historicalTrades
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val fundCapital: StateFlow<FundCapital?> = repository.fundCapitalFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _isDebating = MutableStateFlow(false)
    val isDebating: StateFlow<Boolean> = _isDebating.asStateFlow()

    private val _debateResult = MutableStateFlow<String?>(null)
    val debateResult: StateFlow<String?> = _debateResult.asStateFlow()

    private val _parsedTrade = MutableStateFlow<ActiveTrade?>(null)
    val parsedTrade: StateFlow<ActiveTrade?> = _parsedTrade.asStateFlow()

    private val _decisionStatus = MutableStateFlow<String?>(null)
    val decisionStatus: StateFlow<String?> = _decisionStatus.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    // Initiate pre-trade debate using Gemini or Fallback
    fun initiateDebate(market: String, customPrompt: String) {
        viewModelScope.launch {
            _isDebating.value = true
            _debateResult.value = null
            _parsedTrade.value = null
            _decisionStatus.value = null
            _statusMessage.value = "Establishing secure agent channels. Commencing debate pipeline..."

            val capitalObj = repository.getFundCapital()
            val availableCapital = capitalObj?.totalCapital ?: 5000.0

            try {
                val debateText = apiManager.runDebate(market, customPrompt, availableCapital)
                _debateResult.value = debateText

                // Parse debate text
                val (decision, trade) = parseDebateToActiveTrade(market, debateText, availableCapital)
                _decisionStatus.value = decision
                _parsedTrade.value = trade

                if (decision == "APPROVED" && trade != null) {
                    _statusMessage.value = "CEO approved trade. CFO allocated capital. Awaiting execution."
                } else {
                    _statusMessage.value = "Proposal rejected during debate: $decision"
                }
            } catch (e: Exception) {
                _debateResult.value = "Critical communication interrupt: ${e.localizedMessage}"
                _statusMessage.value = "Failed to run debate. Offline simulation failed."
            } finally {
                _isDebating.value = false
            }
        }
    }

    // Execute the approved trade
    fun executeApprovedTrade() {
        val trade = _parsedTrade.value ?: return
        viewModelScope.launch {
            val capital = repository.getFundCapital() ?: return@launch
            if (capital.cashReserve < trade.capitalRequested) {
                _statusMessage.value = "EXECUTION ABORTED: CFO reported insufficient cash reserves. (Reserve: ₹${String.format("%.2f", capital.cashReserve)}, Required: ₹${String.format("%.2f", trade.capitalRequested)})"
                return@launch
            }

            // Deduct requested capital from Cash Reserve (it goes into active exposure)
            val updatedCapital = capital.copy(
                cashReserve = capital.cashReserve - trade.capitalRequested
            )
            repository.updateFundCapital(updatedCapital)

            // Insert trade as active
            repository.insertActiveTrade(trade)
            
            // Clear current debate state
            _parsedTrade.value = null
            _debateResult.value = null
            _decisionStatus.value = null
            _statusMessage.value = "Trade successfully placed on execution book."
        }
    }

    // Discard current debate proposal
    fun discardProposal() {
        _parsedTrade.value = null
        _debateResult.value = null
        _decisionStatus.value = null
        _statusMessage.value = "Proposal cleared."
    }

    // Simulate price fluctuation for all active trades
    fun simulatePriceTick() {
        viewModelScope.launch {
            val activeList = activeTrades.value
            if (activeList.isEmpty()) return@launch

            for (trade in activeList) {
                val isLong = trade.type == "LONG"
                // Simulate price step. Bias toward target with a random scale based on confidence
                val changePercent = if (Random.nextDouble() < (trade.confidence / 130.0 + 0.1)) {
                    Random.nextDouble(0.001, 0.015) // favorable move
                } else {
                    -Random.nextDouble(0.001, 0.012) // unfavorable move
                }

                val scale = if (isLong) 1.0 + changePercent else 1.0 - changePercent
                val newPrice = trade.currentPrice * scale

                // Check Stop Loss
                val slHit = if (isLong) newPrice <= trade.stopLoss else newPrice >= trade.stopLoss
                // Check Target 3
                val t3Hit = if (isLong) newPrice >= trade.target3 else newPrice <= trade.target3
                // Check Target 2
                val t2Hit = if (isLong) newPrice >= trade.target2 else newPrice <= trade.target2
                // Check Target 1
                val t1Hit = if (isLong) newPrice >= trade.target1 else newPrice <= trade.target1

                when {
                    slHit -> {
                        // Complete trade with Loss
                        val journal = "Stop loss triggered at ₹${String.format("%.2f", trade.stopLoss)}. Position closed automatically by Risk Officer."
                        repository.completeTrade(
                            tradeId = trade.id,
                            exitPrice = trade.stopLoss,
                            status = "LOSS",
                            debateSummary = "Historical debate on ${trade.market} entry",
                            journalEntry = journal
                        )
                    }
                    t3Hit -> {
                        // Complete trade with Target 3 profit
                        val journal = "Ultimate Target 3 triggered at ₹${String.format("%.2f", trade.target3)}. Trade closed with maximum returns."
                        repository.completeTrade(
                            tradeId = trade.id,
                            exitPrice = trade.target3,
                            status = "WIN_T3",
                            debateSummary = "Historical debate on ${trade.market} entry",
                            journalEntry = journal
                        )
                    }
                    t2Hit && Random.nextDouble() < 0.3 -> {
                        // 30% chance to take profit at Target 2
                        val journal = "Partial take profit at Target 2 (₹${String.format("%.2f", trade.target2)}). Closed position."
                        repository.completeTrade(
                            tradeId = trade.id,
                            exitPrice = trade.target2,
                            status = "WIN_T2",
                            debateSummary = "Historical debate on ${trade.market} entry",
                            journalEntry = journal
                        )
                    }
                    t1Hit && Random.nextDouble() < 0.15 -> {
                        // 15% chance to exit at Target 1
                        val journal = "Take profit at Target 1 (₹${String.format("%.2f", trade.target1)}). Handled safely."
                        repository.completeTrade(
                            tradeId = trade.id,
                            exitPrice = trade.target1,
                            status = "WIN_T1",
                            debateSummary = "Historical debate on ${trade.market} entry",
                            journalEntry = journal
                        )
                    }
                    else -> {
                        // Update current price
                        val updated = trade.copy(currentPrice = newPrice)
                        repository.insertActiveTrade(updated)
                    }
                }
            }
        }
    }

    // Force close an active trade manually
    fun forceCloseTrade(tradeId: Int) {
        viewModelScope.launch {
            val trade = repository.getActiveTradeById(tradeId) ?: return@launch
            val isLong = trade.type == "LONG"
            val diff = if (isLong) trade.currentPrice - trade.entry else trade.entry - trade.currentPrice
            val isWin = diff > 0
            val status = if (isWin) "WIN_T1" else "LOSS"
            val journal = "Trade closed manually by CEO decision at current price ₹${String.format("%.2f", trade.currentPrice)}."
            repository.completeTrade(
                tradeId = tradeId,
                exitPrice = trade.currentPrice,
                status = status,
                debateSummary = "Historical debate on ${trade.market} entry",
                journalEntry = journal
            )
            _statusMessage.value = "Trade manually squared-off at market."
        }
    }

    // Reset fund to initial capital and restore agent statuses
    fun resetFund() {
        viewModelScope.launch {
            val capital = FundCapital(
                id = 1,
                totalCapital = 5000.0,
                cashReserve = 4000.0,
                emergencyFund = 1000.0,
                totalProfitLoss = 0.0
            )
            repository.updateFundCapital(capital)

            // Clear active trades
            val activeList = activeTrades.value
            for (trade in activeList) {
                repository.deleteActiveTrade(trade.id)
            }

            // Restore agents to initial configurations
            val currentAgents = agents.value
            for (agent in currentAgents) {
                val baseBudget = when(agent.id) {
                    "CEO" -> 5000.0
                    "CFO" -> 5000.0
                    "CRO" -> 2000.0
                    "CLO" -> 1000.0
                    "CTO" -> 1500.0
                    "COMPLIANCE" -> 1000.0
                    else -> 500.0
                }
                val baseSalary = when(agent.id) {
                    "CEO" -> 500.0
                    "CFO" -> 400.0
                    "CRO" -> 400.0
                    "CLO" -> 350.0
                    "CTO" -> 350.0
                    "COMPLIANCE" -> 350.0
                    else -> 150.0
                }
                val baseRank = when(agent.id) {
                    "CEO" -> "Chief Strategist"
                    "CFO", "CRO" -> "Division Head"
                    "CLO", "CTO", "COMPLIANCE" -> "Portfolio Manager"
                    "BTC" -> "Senior Trader"
                    "SMC", "OPTIONCHAIN" -> "Senior Trader"
                    else -> "Trader"
                }
                val baseRep = when(agent.id) {
                    "CEO" -> 99
                    "CFO" -> 95
                    "CRO" -> 98
                    "CLO" -> 92
                    "CTO" -> 94
                    "COMPLIANCE" -> 91
                    "BTC" -> 88
                    else -> 75
                }
                val baseXP = when(agent.id) {
                    "CEO" -> 5000
                    "CFO" -> 4000
                    "CRO" -> 4200
                    "CLO" -> 3500
                    "CTO" -> 3800
                    "COMPLIANCE" -> 3400
                    "BTC" -> 2400
                    else -> 1200
                }
                repository.updateAgent(agent.copy(
                    walletBalance = baseBudget * 0.3,
                    budget = baseBudget,
                    salary = baseSalary,
                    credits = 100,
                    xp = baseXP,
                    reputation = baseRep,
                    rank = baseRank,
                    isActive = true
                ))
            }
            _statusMessage.value = "AEGIS systems reinitialized to initial ₹5,000 threshold."
        }
    }

    // Direct manual promotion of an agent
    fun promoteAgent(agentId: String) {
        viewModelScope.launch {
            val agent = repository.getAgentById(agentId) ?: return@launch
            val nextRank = when (agent.rank) {
                "Intern" -> "Junior Trader"
                "Junior Trader" -> "Trader"
                "Trader" -> "Senior Trader"
                "Senior Trader" -> "Lead Trader"
                "Lead Trader" -> "Portfolio Manager"
                "Portfolio Manager" -> "Division Head"
                "Division Head" -> "Chief Strategist"
                else -> agent.rank
            }
            if (nextRank != agent.rank) {
                val updated = agent.copy(
                    rank = nextRank,
                    reputation = (agent.reputation + 10).coerceAtMost(100),
                    budget = agent.budget * 1.25,
                    salary = agent.salary * 1.2
                )
                repository.updateAgent(updated)
                _statusMessage.value = "${agent.name} promoted to $nextRank by executive decree."
            }
        }
    }

    // Direct manual demotion of an agent
    fun demoteAgent(agentId: String) {
        viewModelScope.launch {
            val agent = repository.getAgentById(agentId) ?: return@launch
            val prevRank = when (agent.rank) {
                "Chief Strategist" -> "Division Head"
                "Division Head" -> "Portfolio Manager"
                "Portfolio Manager" -> "Lead Trader"
                "Lead Trader" -> "Senior Trader"
                "Senior Trader" -> "Trader"
                "Trader" -> "Junior Trader"
                "Junior Trader" -> "Intern"
                else -> agent.rank
            }
            if (prevRank != agent.rank) {
                val updated = agent.copy(
                    rank = prevRank,
                    reputation = (agent.reputation - 15).coerceAtLeast(10),
                    budget = agent.budget * 0.75,
                    salary = agent.salary * 0.8
                )
                repository.updateAgent(updated)
                _statusMessage.value = "${agent.name} demoted to $prevRank due to performance standards."
            }
        }
    }

    // Internal parsing logic
    private fun parseDebateToActiveTrade(market: String, debateText: String, availableCapital: Double): Pair<String, ActiveTrade?> {
        val decisionMatch = Regex("""\*\s*CEO Decision\s*:\s*(APPROVED|VETOED BY CRO|DENIED BY CFO)""", RegexOption.IGNORE_CASE).find(debateText)
        val decision = decisionMatch?.groupValues?.getOrNull(1)?.uppercase() ?: "APPROVED"

        if (decision != "APPROVED") {
            return Pair(decision, null)
        }

        val entry = Regex("""\*\s*Entry\s*:\s*([0-9.,]+)""").find(debateText)?.groupValues?.getOrNull(1)?.replace(",", "")?.toDoubleOrNull() ?: 100.0
        val sl = Regex("""\*\s*Stop Loss\s*:\s*([0-9.,]+)""").find(debateText)?.groupValues?.getOrNull(1)?.replace(",", "")?.toDoubleOrNull() ?: 98.0
        val t1 = Regex("""\*\s*Target 1\s*:\s*([0-9.,]+)""").find(debateText)?.groupValues?.getOrNull(1)?.replace(",", "")?.toDoubleOrNull() ?: 103.0
        val t2 = Regex("""\*\s*Target 2\s*:\s*([0-9.,]+)""").find(debateText)?.groupValues?.getOrNull(1)?.replace(",", "")?.toDoubleOrNull() ?: 106.0
        val t3 = Regex("""\*\s*Target 3\s*:\s*([0-9.,]+)""").find(debateText)?.groupValues?.getOrNull(1)?.replace(",", "")?.toDoubleOrNull() ?: 110.0
        
        val ev = Regex("""\*\s*Expected Value\s*:\s*([+\-]?[0-9.,]+)""").find(debateText)?.groupValues?.getOrNull(1)?.replace(",", "")?.toDoubleOrNull() ?: 1.5
        val conf = Regex("""\*\s*Confidence\s*:\s*([0-9]+)%?""").find(debateText)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 80
        
        val riskAmt = availableCapital * 0.01
        val isLong = entry > sl
        val riskDistance = if (isLong) entry - sl else sl - entry
        val posSize = if (riskDistance > 0) riskAmt / riskDistance else 1.0
        
        val activeTrade = ActiveTrade(
            market = market,
            type = if (isLong) "LONG" else "SHORT",
            entry = entry,
            stopLoss = sl,
            target1 = t1,
            target2 = t2,
            target3 = t3,
            currentPrice = entry,
            positionSize = posSize,
            capitalRequested = riskAmt,
            status = "ACTIVE",
            trend = if (isLong) "BULLISH" else "BEARISH",
            expectedValue = ev,
            confidence = conf
        )
        
        return Pair(decision, activeTrade)
    }
}

class FundViewModelFactory(private val repository: FundRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(FundViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return FundViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
