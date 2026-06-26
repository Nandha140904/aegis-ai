package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ActiveTrade
import com.example.data.Agent
import com.example.data.FundCapital
import com.example.data.HistoricalTrade
import com.example.ui.theme.*
import com.example.viewmodel.FundViewModel
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.max

@Composable
fun DashboardScreen(viewModel: FundViewModel) {
    val agents by viewModel.agents.collectAsState()
    val activeTrades by viewModel.activeTrades.collectAsState()
    val historicalTrades by viewModel.historicalTrades.collectAsState()
    val fundCapital by viewModel.fundCapital.collectAsState()
    val isDebating by viewModel.isDebating.collectAsState()
    val debateResult by viewModel.debateResult.collectAsState()
    val parsedTrade by viewModel.parsedTrade.collectAsState()
    val decisionStatus by viewModel.decisionStatus.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()

    var activeTab by remember { mutableStateOf("ARENA") } // "ARENA", "TRADES", "AGENTS", "JOURNAL"

    val capital = fundCapital ?: FundCapital(
        id = 1,
        totalCapital = 5000.0,
        cashReserve = 4000.0,
        emergencyFund = 1000.0,
        totalProfitLoss = 0.0
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = AegisBackground,
        bottomBar = {
            AegisBottomNavigation(
                activeTab = activeTab,
                onTabSelected = { activeTab = it },
                activeTradesCount = activeTrades.size
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(AegisBackground)
        ) {
            // Header Area
            AegisHeader(
                capital = capital,
                onReset = { viewModel.resetFund() }
            )

            // Capital KPIs and Progress Towards Milestones
            AegisCapitalKPIs(capital = capital, historicalTrades = historicalTrades)

            // Status message ticker
            statusMessage?.let {
                AegisTicker(message = it)
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Main Tab Content Panel
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                when (activeTab) {
                    "ARENA" -> DebateArenaView(
                        viewModel = viewModel,
                        isDebating = isDebating,
                        debateResult = debateResult,
                        parsedTrade = parsedTrade,
                        decisionStatus = decisionStatus
                    )
                    "TRADES" -> ActiveTradesView(
                        activeTrades = activeTrades,
                        onSimulateTick = { viewModel.simulatePriceTick() },
                        onForceClose = { viewModel.forceCloseTrade(it) }
                    )
                    "AGENTS" -> AgentRegistryView(
                        agents = agents,
                        onPromote = { viewModel.promoteAgent(it) },
                        onDemote = { viewModel.demoteAgent(it) }
                    )
                    "JOURNAL" -> JournalAndPerformanceView(
                        historicalTrades = historicalTrades,
                        capitalHistory = getCapitalChartData(capital.totalCapital, historicalTrades)
                    )
                }
            }
        }
    }
}

@Composable
fun AegisHeader(capital: FundCapital, onReset: () -> Unit) {
    var showResetDialog by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(AegisPrimary, RoundedCornerShape(50))
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "AEGIS FUND OS",
                    color = AegisTextPrimary,
                    fontSize = 18.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
            }
            Text(
                text = "SUPREME COGNITIVE INVESTMENT AUTHORITY",
                color = AegisTextSecondary,
                fontSize = 8.sp,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.sp
            )
        }

        IconButton(
            onClick = { showResetDialog = true },
            modifier = Modifier
                .border(1.dp, AegisBorder, RoundedCornerShape(8.dp))
                .background(AegisSurface)
                .size(36.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = "Reinitialize Operating System",
                tint = AegisError,
                modifier = Modifier.size(18.dp)
            )
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = {
                Text(
                    "REINITIALIZE SYSTEMS",
                    color = AegisError,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            },
            text = {
                Text(
                    "You are about to purge all current active trades, restore agent reputations to base values, and reset active trading capital back to initial ₹5,000 threshold. Proceed?",
                    color = AegisTextPrimary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onReset()
                        showResetDialog = false
                    }
                ) {
                    Text("CONFIRM DECREE", color = AegisError, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("ABORT", color = AegisTextSecondary)
                }
            },
            containerColor = AegisSurface,
            shape = RoundedCornerShape(12.dp)
        )
    }
}

@Composable
fun AegisCapitalKPIs(capital: FundCapital, historicalTrades: List<HistoricalTrade>) {
    // Determine milestone level and goals
    val currentCap = capital.totalCapital
    val (nextMilestoneGoal, milestoneName, rankText) = when {
        currentCap >= 100000.0 -> Triple(250000.0, "Vanguard Executive", "Chief Market Strategist")
        currentCap >= 50000.0 -> Triple(100000.0, "CMS Milestone", "Division Director")
        currentCap >= 20000.0 -> Triple(50000.0, "Director Milestone", "Portfolio Master")
        currentCap >= 15000.0 -> Triple(20000.0, "Master Milestone", "Elite Trader")
        currentCap >= 10000.0 -> Triple(15000.0, "Elite Milestone", "Lead Trader")
        else -> Triple(10000.0, "Double Capital Milestone", "Intern / Trader")
    }

    val milestonePercent = (currentCap / nextMilestoneGoal).coerceIn(0.0, 1.0).toFloat()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .border(1.dp, AegisBorder, RoundedCornerShape(12.dp))
            .background(AegisSurface)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "TOTAL NET CAPITAL",
                    color = AegisTextSecondary,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "₹${String.format("%,.2f", currentCap)}",
                    color = if (capital.totalProfitLoss >= 0) AegisPrimary else AegisError,
                    fontSize = 20.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Text(
                    text = "CASH / EMERGENCY RESERVES",
                    color = AegisTextSecondary,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "₹${String.format("%,.0f", capital.cashReserve)} / ₹${String.format("%,.0f", capital.emergencyFund)}",
                    color = AegisTextPrimary,
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Progress bar towards milestone
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "MILESTONE: $milestoneName",
                color = AegisTextSecondary,
                fontSize = 8.sp,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = "₹${String.format("%.0f", currentCap)} / ₹${String.format("%.0f", nextMilestoneGoal)}",
                color = AegisTertiary,
                fontSize = 8.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .background(AegisBorder, RoundedCornerShape(3.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(milestonePercent)
                    .background(
                        Brush.horizontalGradient(listOf(AegisSecondary, AegisPrimary)),
                        RoundedCornerShape(3.dp)
                    )
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "HEDGE RANK: $rankText",
                color = AegisTertiary,
                fontSize = 8.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold
            )
            val winRate = calculateWinRate(historicalTrades)
            Text(
                text = "WIN RATE: ${String.format("%.1f", winRate)}%",
                color = if (winRate >= 60) AegisPrimary else AegisWarning,
                fontSize = 8.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun AegisTicker(message: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .border(1.dp, AegisPrimary.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
            .background(AegisSuccessBg)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Info,
            contentDescription = "Status Log",
            tint = AegisPrimary,
            modifier = Modifier.size(12.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = message,
            color = AegisPrimary,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun AegisBottomNavigation(activeTab: String, onTabSelected: (String) -> Unit, activeTradesCount: Int) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        color = AegisSurface,
        tonalElevation = 8.dp,
        border = BorderStroke(1.dp, AegisBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavItem(
                label = "DEBATE",
                icon = Icons.Default.PlayArrow,
                selected = activeTab == "ARENA",
                onClick = { onTabSelected("ARENA") }
            )
            BottomNavItem(
                label = "EXPOSURE",
                icon = Icons.Default.Warning,
                selected = activeTab == "TRADES",
                onClick = { onTabSelected("TRADES") },
                badgeCount = activeTradesCount
            )
            BottomNavItem(
                label = "AGENTS",
                icon = Icons.Default.Person,
                selected = activeTab == "AGENTS",
                onClick = { onTabSelected("AGENTS") }
            )
            BottomNavItem(
                label = "JOURNAL",
                icon = Icons.Default.List,
                selected = activeTab == "JOURNAL",
                onClick = { onTabSelected("JOURNAL") }
            )
        }
    }
}

@Composable
fun BottomNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    badgeCount: Int = 0
) {
    val tintColor by animateColorAsState(if (selected) AegisPrimary else AegisTextSecondary)

    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .width(64.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tintColor,
                modifier = Modifier.size(20.dp)
            )
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 10.dp, y = (-4).dp)
                        .background(AegisError, RoundedCornerShape(50))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = badgeCount.toString(),
                        color = Color.White,
                        fontSize = 7.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = tintColor,
            fontSize = 8.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Center
        )
    }
}

// ==========================================
// VIEW 1: PRE-TRADE DEBATE ARENA
// ==========================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebateArenaView(
    viewModel: FundViewModel,
    isDebating: Boolean,
    debateResult: String?,
    parsedTrade: ActiveTrade?,
    decisionStatus: String?
) {
    var selectedMarket by remember { mutableStateOf("NIFTY 50") }
    val markets = listOf("NIFTY 50", "BANKNIFTY", "BTC/USDT", "ETH/USDT", "Gold Spot", "EUR/USD")
    var expandedMarket by remember { mutableStateOf(false) }

    var customThesis by remember { mutableStateOf("") }

    val templates = listOf(
        "SMC liquidity sweep at support with high volume confirmation",
        "Options PCR pivot near Max Pain level with open interest spikes",
        "Bullish order block retest on low timeframe trend shift",
        "Crypto breakout on macroeconomic interest rate momentum",
        "Forex daily swing convergence at critical support"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        if (debateResult == null && !isDebating) {
            // Setup Screen
            Text(
                text = "INITIATE PRE-TRADE ANALYSIS PIPELINE",
                color = AegisTextPrimary,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            // Market dropdown
            ExposedDropdownMenuBox(
                expanded = expandedMarket,
                onExpandedChange = { expandedMarket = it }
            ) {
                OutlinedTextField(
                    value = selectedMarket,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("TARGET ASSET CLASS", color = AegisTextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedMarket) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = AegisTextPrimary,
                        unfocusedTextColor = AegisTextPrimary,
                        focusedBorderColor = AegisSecondary,
                        unfocusedBorderColor = AegisBorder,
                        focusedContainerColor = AegisSurface,
                        unfocusedContainerColor = AegisSurface
                    ),
                    shape = RoundedCornerShape(8.dp)
                )
                ExposedDropdownMenu(
                    expanded = expandedMarket,
                    onDismissRequest = { expandedMarket = false },
                    modifier = Modifier.background(AegisSurface)
                ) {
                    markets.forEach { market ->
                        DropdownMenuItem(
                            text = { Text(market, color = AegisTextPrimary, fontFamily = FontFamily.Monospace) },
                            onClick = {
                                selectedMarket = market
                                expandedMarket = false
                            },
                            modifier = Modifier.background(AegisSurface)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Custom Thesis Input
            OutlinedTextField(
                value = customThesis,
                onValueChange = { customThesis = it },
                label = { Text("CUSTOM TRADING THESIS / RAW HYPOTHESIS", color = AegisTextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace) },
                placeholder = { Text("Describe the structure, indicator spikes, or news alerts driving this trade concept...", color = AegisTextSecondary.copy(alpha = 0.5f), fontSize = 11.sp) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = AegisTextPrimary,
                    unfocusedTextColor = AegisTextPrimary,
                    focusedBorderColor = AegisSecondary,
                    unfocusedBorderColor = AegisBorder,
                    focusedContainerColor = AegisSurface,
                    unfocusedContainerColor = AegisSurface
                ),
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Quick templates
            Text(
                text = "HYPOTHESIS QUICK ACCELERATORS",
                color = AegisTextSecondary,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = 6.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                templates.forEach { template ->
                    Box(
                        modifier = Modifier
                            .border(1.dp, AegisBorder, RoundedCornerShape(16.dp))
                            .background(AegisSurface)
                            .clickable { customThesis = template }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = template,
                            color = AegisSecondary,
                            fontSize = 8.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Action Button
            Button(
                onClick = {
                    val thesis = if (customThesis.trim().isEmpty()) "Standard momentum retest" else customThesis
                    viewModel.initiateDebate(selectedMarket, thesis)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AegisPrimary),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Debate",
                    tint = Color.Black,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "INITIATE COGNITIVE CO-DECISION DEBATE",
                    color = Color.Black,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
        } else if (isDebating) {
            // Debating screen
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.8f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        color = AegisSecondary,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "COMMENCING DEBATE PIPELINE...",
                        color = AegisSecondary,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Polling CFO, CRO, SMC, Sentiment, and Option Chain agents.",
                        color = AegisTextSecondary,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 32.dp)
                    )
                }
            }
        } else {
            // Debate completed display results
            Text(
                text = "DEBATE OUTCOME: $selectedMarket",
                color = AegisSecondary,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            // Decisions Highlight Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .border(
                        1.dp,
                        if (decisionStatus == "APPROVED") AegisPrimary else AegisError,
                        RoundedCornerShape(8.dp)
                    )
                    .background(if (decisionStatus == "APPROVED") AegisSuccessBg else AegisErrorBg)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (decisionStatus == "APPROVED") Icons.Default.Check else Icons.Default.Close,
                    contentDescription = "Decision",
                    tint = if (decisionStatus == "APPROVED") AegisPrimary else AegisError,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "SUPREME DIRECTIVE: ${decisionStatus ?: "REJECTED"}",
                        color = if (decisionStatus == "APPROVED") AegisPrimary else AegisError,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (decisionStatus == "APPROVED") "Capital allocation approved. Safe and compliant to execute." else "Vetoed by Fund management. Risk threshold exceeded.",
                        color = AegisTextPrimary,
                        fontSize = 9.sp
                    )
                }
            }

            // Render Markdown Debate script beautifully
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AegisBorder, RoundedCornerShape(8.dp)),
                colors = CardDefaults.cardColors(containerColor = AegisSurface)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "COGNITIVE CONVERSATION LOG",
                        color = AegisTextSecondary,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    debateResult?.split("\n")?.forEach { line ->
                        if (line.trim().startsWith("#")) {
                            Text(
                                text = line.replace("#", "").trim(),
                                color = AegisTertiary,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                            )
                        } else if (line.trim().startsWith("*")) {
                            val cleanLine = line.replace("*", "").trim()
                            if (cleanLine.contains(":")) {
                                val index = cleanLine.indexOf(":")
                                val key = cleanLine.substring(0, index).trim()
                                val value = cleanLine.substring(index + 1).trim()
                                Row(modifier = Modifier.padding(vertical = 2.dp)) {
                                    Text(
                                        text = "$key: ",
                                        color = AegisSecondary,
                                        fontSize = 9.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = value,
                                        color = AegisTextPrimary,
                                        fontSize = 9.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            } else {
                                Text(
                                    text = cleanLine,
                                    color = AegisTextPrimary,
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                            }
                        } else if (line.trim().isNotEmpty()) {
                            Text(
                                text = line.trim(),
                                color = AegisTextSecondary,
                                fontSize = 9.sp,
                                modifier = Modifier.padding(vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = { viewModel.discardProposal() },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AegisTextSecondary),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, AegisBorder)
                ) {
                    Text("DISCARD DECREE", fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                }

                if (decisionStatus == "APPROVED" && parsedTrade != null) {
                    Button(
                        onClick = { viewModel.executeApprovedTrade() },
                        modifier = Modifier
                            .weight(1.2f)
                            .height(44.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AegisPrimary),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Execute",
                            tint = Color.Black,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "EXECUTE DIRECTIVE",
                            color = Color.Black,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

// ==========================================
// VIEW 2: ACTIVE EXPOSURES (TRADES)
// ==========================================
@Composable
fun ActiveTradesView(
    activeTrades: List<ActiveTrade>,
    onSimulateTick: () -> Unit,
    onForceClose: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "ACTIVE PORTFOLIO EXPOSURE",
                    color = AegisTextPrimary,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "${activeTrades.size} live market exposures active.",
                    color = AegisTextSecondary,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            if (activeTrades.isNotEmpty()) {
                Button(
                    onClick = onSimulateTick,
                    colors = ButtonDefaults.buttonColors(containerColor = AegisSecondary),
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Simulate Tick",
                        tint = Color.Black,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        "SIMULATE MARKET TICK",
                        color = Color.Black,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (activeTrades.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "Empty",
                        tint = AegisTextSecondary.copy(alpha = 0.3f),
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "ZERO ACTIVE RISK DETECTED",
                        color = AegisTextSecondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Initialize debate pipeline on assets in 'DEBATE' tab to spawn trades.",
                        color = AegisTextSecondary.copy(alpha = 0.6f),
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 32.dp)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(activeTrades) { trade ->
                    ActiveTradeCard(trade = trade, onForceClose = onForceClose)
                }
            }
        }
    }
}

@Composable
fun ActiveTradeCard(trade: ActiveTrade, onForceClose: (Int) -> Unit) {
    val isLong = trade.type == "LONG"
    val diff = if (isLong) trade.currentPrice - trade.entry else trade.entry - trade.currentPrice
    val profitLoss = trade.positionSize * diff
    val profitPct = (diff / trade.entry) * 100

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, AegisBorder, RoundedCornerShape(10.dp)),
        colors = CardDefaults.cardColors(containerColor = AegisSurface)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = trade.market,
                            color = AegisTextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .background(
                                    if (isLong) AegisSuccessBg else AegisErrorBg,
                                    RoundedCornerShape(4.dp)
                                )
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = trade.type,
                                color = if (isLong) AegisPrimary else AegisError,
                                fontSize = 8.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = "Confidence: ${trade.confidence}% | EV: ${String.format("%.2f", trade.expectedValue)}",
                        color = AegisTextSecondary,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "₹${String.format("%+.2f", profitLoss)}",
                        color = if (profitLoss >= 0) AegisPrimary else AegisError,
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${String.format("%+.2f", profitPct)}%",
                        color = if (profitLoss >= 0) AegisPrimary else AegisError,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Pricing Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PriceItem("ENTRY", trade.entry)
                PriceItem("CURRENT", trade.currentPrice, color = if (profitLoss >= 0) AegisPrimary else AegisError)
                PriceItem("STOP LOSS", trade.stopLoss)
                PriceItem("TARGET 3", trade.target3)
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Progress bar mapping current price between SL, Entry, and Target 3
            val range = trade.target3 - trade.stopLoss
            val progress = if (range != 0.0) {
                ((trade.currentPrice - trade.stopLoss) / range).coerceIn(0.0, 1.0).toFloat()
            } else 0.5f

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .background(AegisBorder, RoundedCornerShape(4.dp))
            ) {
                // Background visual markings
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(modifier = Modifier.size(1.dp))
                    Box(modifier = Modifier.size(1.dp).background(AegisTextSecondary.copy(alpha = 0.5f))) // entry marker
                    Box(modifier = Modifier.size(1.dp))
                }
                
                // Active bar
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress)
                        .background(
                            if (profitLoss >= 0) AegisPrimary.copy(alpha = 0.6f) else AegisError.copy(alpha = 0.6f),
                            RoundedCornerShape(4.dp)
                        )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Close button
            OutlinedButton(
                onClick = { onForceClose(trade.id) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp),
                border = BorderStroke(1.dp, AegisError.copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AegisError),
                shape = RoundedCornerShape(6.dp),
                contentPadding = PaddingValues(0.dp)
            ) {
                Text(
                    text = "FORCE LIQUIDATION (SQUARE-OFF)",
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun PriceItem(label: String, price: Double, color: Color = AegisTextPrimary) {
    Column {
        Text(label, color = AegisTextSecondary, fontSize = 7.sp, fontFamily = FontFamily.Monospace)
        Text(String.format("%,.2f", price), color = color, fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
    }
}

// ==========================================
// VIEW 3: AGENTS REGISTRY
// ==========================================
@Composable
fun AgentRegistryView(
    agents: List<Agent>,
    onPromote: (String) -> Unit,
    onDemote: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "AGENT REGISTRY & CORPORATE STRUCTURE",
            color = AegisTextPrimary,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            val core = agents.filter { it.type == "CORE" }
            val specialists = agents.filter { it.type == "SPECIALIST" }

            item {
                CategoryHeader("EXECUTIVE TEAM")
            }
            items(core) { agent ->
                AgentCard(agent = agent, onPromote = onPromote, onDemote = onDemote)
            }

            item {
                Spacer(modifier = Modifier.height(12.dp))
                CategoryHeader("MARKET & RISK SPECIALISTS")
            }
            items(specialists) { agent ->
                AgentCard(agent = agent, onPromote = onPromote, onDemote = onDemote)
            }
        }
    }
}

@Composable
fun CategoryHeader(title: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            color = AegisTertiary,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(AegisBorder)
        )
    }
}

@Composable
fun AgentCard(agent: Agent, onPromote: (String) -> Unit, onDemote: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, AegisBorder, RoundedCornerShape(8.dp)),
        colors = CardDefaults.cardColors(containerColor = AegisSurface)
    ) {
        Column(
            modifier = Modifier
                .clickable { expanded = !expanded }
                .padding(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(
                                if (agent.isActive) AegisPrimary else AegisError,
                                RoundedCornerShape(50)
                            )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = agent.name,
                            color = AegisTextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = agent.rank,
                            color = AegisSecondary,
                            fontSize = 8.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Rep: ${agent.reputation}%",
                        color = if (agent.reputation >= 85) AegisPrimary else AegisWarning,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = "Expand",
                        tint = AegisTextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 8.dp)) {
                    Text(
                        text = agent.description,
                        color = AegisTextSecondary,
                        fontSize = 9.sp,
                        lineHeight = 12.sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MetricItem("EXP POINTS", "${agent.xp} XP")
                        MetricItem("CREDITS", "${agent.credits} CR")
                        MetricItem("CAPITAL BGT", "₹${String.format("%.0f", agent.budget)}")
                        MetricItem("SALARY", "₹${String.format("%.0f", agent.salary)}")
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onDemote(agent.id) },
                            modifier = Modifier
                                .weight(1f)
                                .height(26.dp),
                            border = BorderStroke(1.dp, AegisError.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AegisError),
                            shape = RoundedCornerShape(4.dp),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text("DEMOTE", fontSize = 8.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = { onPromote(agent.id) },
                            modifier = Modifier
                                .weight(1f)
                                .height(26.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AegisPrimary),
                            shape = RoundedCornerShape(4.dp),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text("PROMOTE", color = Color.Black, fontSize = 8.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MetricItem(label: String, value: String) {
    Column {
        Text(label, color = AegisTextSecondary, fontSize = 7.sp, fontFamily = FontFamily.Monospace)
        Text(value, color = AegisTextPrimary, fontSize = 8.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
    }
}

// ==========================================
// VIEW 4: PERFORMANCE JOURNAL
// ==========================================
@Composable
fun JournalAndPerformanceView(
    historicalTrades: List<HistoricalTrade>,
    capitalHistory: List<Double>
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "PERFORMANCE ANALYTICS & LEDGER",
            color = AegisTextPrimary,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        // Custom drawn Capital Growth Line Chart
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .border(1.dp, AegisBorder, RoundedCornerShape(10.dp)),
            colors = CardDefaults.cardColors(containerColor = AegisSurface)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = "HISTORICAL CAPITAL APPRECIATION",
                    color = AegisTextSecondary,
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))
                
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    CapitalLineChart(data = capitalHistory)
                }
                
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("START: ₹5,000", color = AegisTextSecondary, fontSize = 7.sp, fontFamily = FontFamily.Monospace)
                    Text("CURRENT: ₹${String.format("%.0f", capitalHistory.lastOrNull() ?: 5000.0)}", color = AegisPrimary, fontSize = 7.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "TRADING JOURNAL LEDGER (${historicalTrades.size} COMPLETED TRADES)",
            color = AegisTertiary,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        if (historicalTrades.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "NO COMPLETED DIRECTIVES REGISTERED.",
                    color = AegisTextSecondary,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                historicalTrades.forEach { trade ->
                    HistoricalTradeCard(trade = trade)
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun CapitalLineChart(data: List<Double>) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height

        val maxVal = data.maxOrNull() ?: 5000.0
        val minVal = data.minOrNull() ?: 5000.0
        val diff = max(maxVal - minVal, 100.0)
        
        val padY = height * 0.1f
        val chartHeight = height - (padY * 2)

        val points = data.mapIndexed { index, value ->
            val x = if (data.size > 1) {
                index.toFloat() / (data.size - 1) * width
            } else {
                width / 2
            }
            val y = padY + (chartHeight - ((value - minVal) / diff * chartHeight)).toFloat()
            Offset(x, y)
        }

        // Draw gridlines
        val gridLinesCount = 3
        for (i in 0..gridLinesCount) {
            val y = padY + (chartHeight / gridLinesCount * i)
            drawLine(
                color = AegisBorder.copy(alpha = 0.5f),
                start = Offset(0f, y),
                end = Offset(width, y),
                strokeWidth = 1f
            )
        }

        if (points.size > 1) {
            val strokePath = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (i in 1 until points.size) {
                    lineTo(points[i].x, points[i].y)
                }
            }

            // Filled Gradient beneath the line
            val fillPath = Path().apply {
                addPath(strokePath)
                lineTo(points.last().x, height)
                lineTo(points.first().x, height)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(AegisPrimary.copy(alpha = 0.25f), Color.Transparent),
                    startY = padY,
                    endY = height
                )
            )

            drawPath(
                path = strokePath,
                color = AegisPrimary,
                style = Stroke(width = 3f)
            )

            // Draw anchor circles
            points.forEach { point ->
                drawCircle(
                    color = AegisSecondary,
                    radius = 4f,
                    center = point
                )
            }
        }
    }
}

@Composable
fun HistoricalTradeCard(trade: HistoricalTrade) {
    var expanded by remember { mutableStateOf(false) }
    val isWin = trade.profitLoss >= 0

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, AegisBorder, RoundedCornerShape(8.dp)),
        colors = CardDefaults.cardColors(containerColor = AegisSurface)
    ) {
        Column(
            modifier = Modifier
                .clickable { expanded = !expanded }
                .padding(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = trade.market,
                            color = AegisTextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .background(
                                    if (isWin) AegisSuccessBg else AegisErrorBg,
                                    RoundedCornerShape(4.dp)
                                )
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = trade.status,
                                color = if (isWin) AegisPrimary else AegisError,
                                fontSize = 7.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    val formattedDate = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(trade.timestamp))
                    Text(
                        text = "Closed at: $formattedDate | Type: ${trade.type}",
                        color = AegisTextSecondary,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Text(
                    text = "₹${String.format("%+.2f", trade.profitLoss)}",
                    color = if (isWin) AegisPrimary else AegisError,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 8.dp)) {
                    Divider(color = AegisBorder, modifier = Modifier.padding(vertical = 6.dp))
                    
                    Text(
                        text = "CHIEF LEARNING OFFICER FEEDBACK:",
                        color = AegisSecondary,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = trade.lessons,
                        color = AegisTextPrimary,
                        fontSize = 9.sp,
                        modifier = Modifier.padding(top = 2.dp)
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "PERFORMANCE IMPACTS ON ORG:",
                        color = AegisTertiary,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = trade.performanceImpact.ifEmpty { "Stable operations maintained." },
                        color = AegisTextSecondary,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(top = 2.dp)
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "EXECUTIVE JOURNAL:",
                        color = AegisTextSecondary,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = trade.journalEntry,
                        color = AegisTextSecondary,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
    }
}

// ==========================================
// UTILITY CALCULATIONS
// ==========================================
private fun calculateWinRate(trades: List<HistoricalTrade>): Double {
    if (trades.isEmpty()) return 0.0
    val wins = trades.count { it.status.startsWith("WIN") }
    return (wins.toDouble() / trades.size) * 100.0
}

private fun getCapitalChartData(currentCap: Double, trades: List<HistoricalTrade>): List<Double> {
    if (trades.isEmpty()) return listOf(5000.0, currentCap)
    
    // Reconstruct history from initial 5000.0 upwards
    val list = mutableListOf<Double>()
    var runCap = 5000.0
    list.add(runCap)
    
    // Traverse historical trades from oldest to newest
    trades.reversed().forEach { trade ->
        runCap += trade.profitLoss
        list.add(runCap)
    }
    return list
}
