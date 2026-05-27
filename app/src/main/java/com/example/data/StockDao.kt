package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface StockDao {
    @Query("SELECT * FROM stocks ORDER BY ticker ASC")
    fun getAllStocks(): Flow<List<Stock>>

    @Query("SELECT * FROM stocks WHERE ticker = :ticker LIMIT 1")
    fun getStockByTicker(ticker: String): Flow<Stock?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStocks(stocks: List<Stock>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStock(stock: Stock)

    @Query("SELECT * FROM stock_price_history WHERE ticker = :ticker ORDER BY timestamp ASC")
    fun getPriceHistory(ticker: String): Flow<List<StockPriceHistory>>

    @Query("SELECT * FROM stock_price_history ORDER BY timestamp ASC")
    fun getAllPriceHistory(): Flow<List<StockPriceHistory>>

    @Insert
    suspend fun insertPriceHistory(history: StockPriceHistory)

    @Query("SELECT * FROM crawl_logs ORDER BY timestamp DESC LIMIT 100")
    fun getCrawlLogs(): Flow<List<CrawlLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCrawlLog(log: CrawlLog)

    @Query("DELETE FROM stock_price_history WHERE ticker = :ticker")
    suspend fun clearHistoryForTicker(ticker: String)

    @Query("DELETE FROM stock_price_history WHERE timestamp < :cutoff")
    suspend fun deletePriceHistoryOlderThan(cutoff: Long)

    @Query("DELETE FROM stocks WHERE lastUpdated < :cutoff")
    suspend fun deleteInactiveStocks(cutoff: Long)

    @Query("DELETE FROM stock_price_history")
    suspend fun clearAllPriceHistory()

    @Query("DELETE FROM crawl_logs")
    suspend fun clearAllCrawlLogs()

    @Query("SELECT COUNT(*) FROM stock_price_history")
    suspend fun getHistoryCount(): Int

    @Query("SELECT COUNT(*) FROM crawl_logs")
    suspend fun getLogsCount(): Int

    @Query("SELECT * FROM api_sources ORDER BY isDefault DESC, name ASC")
    fun getAllApiSources(): Flow<List<ApiSource>>

    @Query("SELECT * FROM api_sources WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveApiSource(): ApiSource?

    @Query("SELECT * FROM api_sources WHERE isDefault = 1 LIMIT 1")
    suspend fun getDefaultApiSource(): ApiSource?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertApiSource(source: ApiSource)

    @Delete
    suspend fun deleteApiSource(source: ApiSource)

    @Query("UPDATE api_sources SET isActive = 0")
    suspend fun deactivateAllApiSources()

    @Query("UPDATE api_sources SET isActive = 1 WHERE id = :id")
    suspend fun activateApiSource(id: Long)
}
