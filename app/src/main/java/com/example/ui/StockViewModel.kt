package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed interface StockUiState {
    object Loading : StockUiState
    data class Success(
        val stocks: List<Stock>,
        val trendingStocks: List<Stock>,
        val selectedStock: Stock?,
        val selectedStockHistory: List<StockPriceHistory>,
        val allPriceHistory: List<StockPriceHistory>,
        val searchResults: List<Stock>,
        val currentTab: Int, // 0 = Stocks, 1 = Trending, 2 = Crawl Logs, 3 = Analytics
        val crawlLogs: List<CrawlLog>,
        val searchSymbolQuery: String,
        val isLiveMode: Boolean,
        val isCrawlingNow: Boolean,
        val trackingIntervalSeconds: Int,
        val isAutoTrackingOn: Boolean,
        val dbStats: DbStats,
        val apiSources: List<ApiSource> = emptyList()
    ) : StockUiState
}

data class CrawlerConfigState(
    val currentTab: Int = 0,
    val isLiveMode: Boolean = true,
    val isCrawlingNow: Boolean = false,
    val trackingIntervalSeconds: Int = 10,
    val isAutoTrackingOn: Boolean = true,
    val dbStats: DbStats = DbStats(0, 0),
    val searchQuery: String = ""
)

class StockViewModel(application: Application) : AndroidViewModel(application) {

    private val database = StockDatabase.getDatabase(application)
    private val repository = StockRepository(application, database.stockDao())

    // Internal State Observables
    private val _selectedTicker = MutableStateFlow<String?>("RELIANCE")
    
    // Unified Configuration State to bypass 5-parameter limit of kotlinx.coroutines.flow.combine
    private val _configState = MutableStateFlow(CrawlerConfigState())

    private var autoTrackingJob: Job? = null

    init {
        viewModelScope.launch {
            repository.initializeDatabaseIfEmpty()
            repository.pruneInactiveTicksAndStocks()
            
            // Check & trigger daily market open crawl
            repository.checkAndTriggerDailyMarketOpenUpdate(_configState.value.isLiveMode)
            
            updateStats()
            setupAutoTracker()
            // Always fetch latest stock data immediately on load to prevent outdated data
            triggerCrawl()
        }
    }

    private fun setupAutoTracker() {
        autoTrackingJob?.cancel()
        val current = _configState.value
        if (current.isAutoTrackingOn) {
            autoTrackingJob = viewModelScope.launch {
                while (true) {
                    delay(_configState.value.trackingIntervalSeconds * 1000L)
                    try {
                        // Check daily market-open trigger as well
                        repository.checkAndTriggerDailyMarketOpenUpdate(_configState.value.isLiveMode)
                        
                        triggerCrawl()
                    } catch (e: Exception) {
                        // Suppressed internally
                    }
                }
            }
        }
    }

    private suspend fun updateStats() {
        val stats = repository.getDbStatistics()
        _configState.update { it.copy(dbStats = stats) }
    }

    // Selected stock's real-time history
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val _selectedStockHistory: Flow<List<StockPriceHistory>> = _selectedTicker
        .flatMapLatest { ticker ->
            if (ticker != null) {
                repository.getPriceHistory(ticker)
            } else {
                flowOf(emptyList())
            }
        }

    // Selected stock information
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val _selectedStock: Flow<Stock?> = _selectedTicker
        .flatMapLatest { ticker ->
            if (ticker != null) {
                repository.getStockByTicker(ticker)
            } else {
                flowOf(null)
            }
        }

    // Expose final Reactively Combined state
    val uiState: StateFlow<StockUiState> = combine(
        combine(repository.allStocks, repository.allPriceHistory) { stocks, history -> Pair(stocks, history) },
        repository.crawlLogs,
        _selectedStock,
        _selectedStockHistory,
        combine(_configState, repository.allApiSources) { config, apis -> Pair(config, apis) }
    ) { stocksHistoryPair, logs, selected, history, configApisPair ->
        val allStocks = stocksHistoryPair.first
        val allHistory = stocksHistoryPair.second
        val config = configApisPair.first
        val apiSources = configApisPair.second
        
        val filtered = if (config.searchQuery.isBlank()) {
            allStocks
        } else {
            allStocks.filter { 
                it.ticker.contains(config.searchQuery, ignoreCase = true) || 
                it.companyName.contains(config.searchQuery, ignoreCase = true) || 
                it.sector.contains(config.searchQuery, ignoreCase = true)
            }
        }

        // Trending algorithm
        val trendingList = allStocks.filter { it.isTrending || Math.abs(it.percentChange) > 1.15 }
            .sortedByDescending { Math.abs(it.percentChange) }

        StockUiState.Success(
            stocks = filtered,
            trendingStocks = trendingList,
            selectedStock = selected,
            selectedStockHistory = history,
            allPriceHistory = allHistory,
            searchResults = filtered,
            currentTab = config.currentTab,
            crawlLogs = logs,
            searchSymbolQuery = config.searchQuery,
            isLiveMode = config.isLiveMode,
            isCrawlingNow = config.isCrawlingNow,
            trackingIntervalSeconds = config.trackingIntervalSeconds,
            isAutoTrackingOn = config.isAutoTrackingOn,
            dbStats = config.dbStats,
            apiSources = apiSources
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = StockUiState.Loading
    )

    // UI Interactive Event Handlers
    fun selectStock(ticker: String) {
        _selectedTicker.value = ticker
    }

    fun selectTab(tabIndex: Int) {
        _configState.update { it.copy(currentTab = tabIndex) }
    }

    fun updateSearchQuery(query: String) {
        _configState.update { it.copy(searchQuery = query) }
    }

    fun setLiveMode(enabled: Boolean) {
        _configState.update { it.copy(isLiveMode = enabled) }
    }

    fun setAutoTracking(enabled: Boolean) {
        _configState.update { it.copy(isAutoTrackingOn = enabled) }
        setupAutoTracker()
    }

    fun setTrackingInterval(seconds: Int) {
        _configState.update { it.copy(trackingIntervalSeconds = Math.max(5, seconds)) }
        setupAutoTracker()
    }

    fun triggerCrawl() {
        if (_configState.value.isCrawlingNow) return
        viewModelScope.launch {
            _configState.update { it.copy(isCrawlingNow = true) }
            try {
                repository.performCrawl(_configState.value.isLiveMode)
                updateStats()
            } catch (e: Exception) {
                // Background network exceptions handled gracefully
            } finally {
                _configState.update { it.copy(isCrawlingNow = false) }
            }
        }
    }

    fun syncFromFlatFile() {
        viewModelScope.launch {
            _configState.update { it.copy(isCrawlingNow = true) }
            try {
                repository.syncFromFlatFile()
                updateStats()
            } catch (e: Exception) {
                // Handled gracefully
            } finally {
                _configState.update { it.copy(isCrawlingNow = false) }
            }
        }
    }

    fun clearLogs() {
        viewModelScope.launch {
            repository.clearCrawlLogs()
            updateStats()
        }
    }

    fun pruneInactiveTicks() {
        viewModelScope.launch {
            repository.pruneInactiveTicksAndStocks()
            updateStats()
        }
    }

    fun clearTickerHistory(ticker: String) {
        viewModelScope.launch {
            repository.clearHistoryLogs(ticker)
            updateStats()
        }
    }

    fun quickInjectRandomVolatility() {
        viewModelScope.launch {
            repository.performCrawl(false)
            updateStats()
        }
    }

    fun addApiSource(name: String, urlPattern: String, usesAuth: Boolean, username: String, tokenOrPassword: String, customHeadersJson: String) {
        viewModelScope.launch {
            repository.addApiSource(name, urlPattern, usesAuth, username, tokenOrPassword, customHeadersJson)
        }
    }

    fun updateApiSource(source: ApiSource) {
        viewModelScope.launch {
            repository.updateApiSource(source)
        }
    }

    fun deleteApiSource(source: ApiSource) {
        viewModelScope.launch {
            repository.deleteApiSource(source)
        }
    }

    fun selectApiSource(id: Long) {
        viewModelScope.launch {
            repository.selectApiSource(id)
        }
    }
}
