package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.StockUiState
import com.example.ui.StockViewModel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import com.example.ui.screens.CrawlerConsoleScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.StockAnalysisScreen
import com.example.ui.screens.StockDetailScreen
import com.example.ui.screens.VolumePatternsScreen
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    private val viewModel: StockViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                val state by viewModel.uiState.collectAsState()

                Scaffold(
                    modifier = Modifier.fillMaxSize().statusBarsPadding(),
                    bottomBar = {
                        if (state is StockUiState.Success) {
                            val successState = state as StockUiState.Success
                            NavigationBar(
                                modifier = Modifier
                                    .testTag("bottom_nav_bar")
                                    .navigationBarsPadding(),
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                NavigationBarItem(
                                    selected = successState.currentTab == 0,
                                    onClick = { viewModel.selectTab(0) },
                                    icon = { Icon(Icons.Default.List, contentDescription = "Dashboard") },
                                    label = { Text("NSE Market") },
                                    modifier = Modifier.testTag("nav_tab_dashboard")
                                )
                                NavigationBarItem(
                                    selected = successState.currentTab == 1,
                                    onClick = { viewModel.selectTab(1) },
                                    icon = { Icon(Icons.Default.Star, contentDescription = "Advisor") },
                                    label = { Text("AI Advisor") },
                                    modifier = Modifier.testTag("nav_tab_advisor")
                                )
                                NavigationBarItem(
                                    selected = successState.currentTab == 2,
                                    onClick = { viewModel.selectTab(2) },
                                    icon = { Icon(Icons.Default.Search, contentDescription = "Volume Radar") },
                                    label = { Text("Volume Scan") },
                                    modifier = Modifier.testTag("nav_tab_volume")
                                )
                                NavigationBarItem(
                                    selected = successState.currentTab == 3,
                                    onClick = { viewModel.selectTab(3) },
                                    icon = { Icon(Icons.Default.Info, contentDescription = "Selected Detail") },
                                    label = { Text("Stock Detail") },
                                    modifier = Modifier.testTag("nav_tab_detail")
                                )
                                NavigationBarItem(
                                    selected = successState.currentTab == 4,
                                    onClick = { viewModel.selectTab(4) },
                                    icon = { Icon(Icons.Default.Settings, contentDescription = "Crawler Control") },
                                    label = { Text("Crawler Engine") },
                                    modifier = Modifier.testTag("nav_tab_crawler")
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = innerPadding.calculateBottomPadding())
                    ) {
                        when (val s = state) {
                            is StockUiState.Loading -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            }
                            is StockUiState.Success -> {
                                MainContent(
                                    state = s,
                                    viewModel = viewModel
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MainContent(
    state: StockUiState.Success,
    viewModel: StockViewModel,
    modifier: Modifier = Modifier
) {
    // Top Index Banner (Like a scrolling market index summary)
    val nifty50SimGroup = remember(state.stocks) {
        // Calculate dynamic NSE NIFTY Indicator
        val niftyStocks = state.stocks.filter { it.isNifty50 }
        val currentSum = niftyStocks.sumOf { it.currentPrice }
        val openSum = niftyStocks.sumOf { it.openPrice }
        val rawDiff = currentSum - openSum
        val pctChange = if (openSum > 0) (rawDiff / openSum) * 100.0 else 0.0
        
        NiftyIndicatorInfo(
            value = 22400.0 + (currentSum / 12.0),
            change = rawDiff / 12.0,
            pctChange = pctChange
        )
    }

    val isPositive = nifty50SimGroup.pctChange >= 0
    val indexColor = if (isPositive) Color(0xFF2E7D32) else Color(0xFFC62828)

    Column(
        modifier = modifier
            .fillMaxSize()
    ) {
        // 1. Custom Sophisticated Dark Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = "Monitoring Icon",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column {
                    Text(
                        text = "NSE Crawler",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (state.isAutoTrackingOn) "CRAWLER ACTIVE • LIVE" else "CRAWLER SUSPENDED",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        ),
                        color = if (state.isAutoTrackingOn) Color(0xFFB4E5A2) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { /* decorative */ },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Settings",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // 2. Dual Market Summary Card Chips (NIFTY 50 and Source Mode)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .padding(12.dp)
            ) {
                Column {
                    Text(
                        text = "NIFTY 50",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "₹${String.format("%,.2f", nifty50SimGroup.value)}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isPositive) Color(0xFFB4E5A2) else Color(0xFFF2B8B5)
                        )
                        Text(
                            text = "${if (isPositive) "+" else ""}${String.format("%.2f", nifty50SimGroup.pctChange)}%",
                            style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp),
                            fontWeight = FontWeight.Bold,
                            color = if (isPositive) Color(0xFFB4E5A2) else Color(0xFFF2B8B5),
                            modifier = Modifier.padding(bottom = 1.dp)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .padding(12.dp)
            ) {
                Column {
                    Text(
                        text = "FEED SOURCE ENGINE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (state.isLiveMode) "LIVE API FEED" else "TICK SIMULATOR",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (state.isLiveMode) Color(0xFFD0BCFF) else MaterialTheme.colorScheme.secondary,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // 2. Active Tab Router
        Box(modifier = Modifier.weight(1f)) {
            when (state.currentTab) {
                0 -> {
                    DashboardScreen(
                        state = state,
                        onStockSelected = { ticker ->
                            viewModel.selectStock(ticker)
                            viewModel.selectTab(3) // Transition to Stock Detail tab
                        },
                        onSearchChanged = { query ->
                            viewModel.updateSearchQuery(query)
                        }
                    )
                }
                1 -> {
                    StockAnalysisScreen(
                        state = state,
                        onStockSelected = { ticker ->
                            viewModel.selectStock(ticker)
                            viewModel.selectTab(3) // Transition to Stock Detail tab
                        },
                        onTriggerCrawl = {
                            viewModel.triggerCrawl()
                        }
                    )
                }
                2 -> {
                    VolumePatternsScreen(
                        state = state,
                        onStockSelected = { ticker ->
                            viewModel.selectStock(ticker)
                            viewModel.selectTab(3) // Transition to Stock Detail tab
                        }
                    )
                }
                3 -> {
                    StockDetailScreen(
                        stock = state.selectedStock,
                        history = state.selectedStockHistory,
                        onResetHistory = { ticker ->
                            viewModel.clearTickerHistory(ticker)
                        }
                    )
                }
                4 -> {
                    CrawlerConsoleScreen(
                        state = state,
                        onTriggerCrawl = { viewModel.triggerCrawl() },
                        onToggleLiveMode = { viewModel.setLiveMode(it) },
                        onToggleAutoTracking = { viewModel.setAutoTracking(it) },
                        onIntervalChanged = { viewModel.setTrackingInterval(it) },
                        onClearLogs = { viewModel.clearLogs() },
                        onInjectVolatility = { viewModel.quickInjectRandomVolatility() },
                        onSyncFromFlatFile = { viewModel.syncFromFlatFile() },
                        onPruneInactiveTicks = { viewModel.pruneInactiveTicks() },
                        onAddApiSource = { name, urlPattern, usesAuth, username, token, headers ->
                            viewModel.addApiSource(name, urlPattern, usesAuth, username, token, headers)
                        },
                        onDeleteApiSource = { source ->
                            viewModel.deleteApiSource(source)
                        },
                        onSelectApiSource = { id ->
                            viewModel.selectApiSource(id)
                        }
                    )
                }
            }
        }
    }
}

data class NiftyIndicatorInfo(
    val value: Double,
    val change: Double,
    val pctChange: Double
)
