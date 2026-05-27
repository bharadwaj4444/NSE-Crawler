package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "stocks")
data class Stock(
    @PrimaryKey val ticker: String, // e.g. "RELIANCE"
    val companyName: String,
    val currentPrice: Double,
    val openPrice: Double,
    val dailyHigh: Double,
    val dailyLow: Double,
    val volume: Long,
    val percentChange: Double,
    val isTrending: Boolean,
    val trendingReason: String,
    val sector: String,
    val lastUpdated: Long,
    val peRatio: Double = 25.0,
    val pbRatio: Double = 3.5,
    val deliveryPercentage: Double = 45.0,
    val isNifty50: Boolean = true
)

@Entity(tableName = "stock_price_history")
data class StockPriceHistory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ticker: String,
    val price: Double,
    val percentChange: Double,
    val volume: Long,
    val timestamp: Long
)

@Entity(tableName = "crawl_logs")
data class CrawlLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val status: String, // "SUCCESS", "FAILURE", "INFO"
    val message: String,
    val source: String // "LIVE_NSE" or "ENGINE_SIM"
)

@Entity(tableName = "api_sources")
data class ApiSource(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val urlPattern: String, // e.g., "https://query1.finance.yahoo.com/v7/finance/quote?symbols={symbols}"
    val isActive: Boolean = false,
    val usesAuth: Boolean = false,
    val username: String = "",
    val tokenOrPassword: String = "",
    val customHeadersJson: String = "", // Header JSON
    val isDefault: Boolean = false
)

