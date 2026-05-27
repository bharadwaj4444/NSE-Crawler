package com.example.network

import android.util.Log
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class LiveStockQuote(
    val ticker: String,
    val price: Double,
    val open: Double,
    val high: Double,
    val low: Double,
    val volume: Long,
    val prevClose: Double,
    val timestamp: Long
)

class YFinanceService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    /**
     * Fetches real-time stock quotes from Yahoo Finance for a given Indian symbol.
     * Tickers are queried as [ticker].NS representing National Stock Exchange (NSE) listings.
     */
    fun fetchNseQuote(ticker: String): LiveStockQuote? {
        val quotes = fetchNseQuotes(listOf(ticker))
        return quotes.firstOrNull()
    }

    /**
     * Fetches real-time stock quotes from Yahoo Finance for a batch of Indian symbols.
     * Tickers are queried as symbol.NS representing National Stock Exchange (NSE) listings.
     */
    fun fetchNseQuotes(tickers: List<String>): List<LiveStockQuote> {
        if (tickers.isEmpty()) return emptyList()
        val symbolsCsv = tickers.joinToString(",") { "$it.NS" }
        val url = "https://query1.finance.yahoo.com/v7/finance/quote?symbols=$symbolsCsv"

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
            .header("Accept", "application/json")
            .build()

        val results = mutableListOf<LiveStockQuote>()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.e("YFinanceService", "Failed to batch fetch stocks: HTTP ${response.code}")
                    return emptyList()
                }

                val bodyString = response.body?.string() ?: return emptyList()
                val rootJson = JSONObject(bodyString)
                val quoteResponse = rootJson.optJSONObject("quoteResponse") ?: return emptyList()
                val resultArr = quoteResponse.optJSONArray("result") ?: return emptyList()

                for (i in 0 until resultArr.length()) {
                    val obj = resultArr.getJSONObject(i)
                    val rawSymbol = obj.optString("symbol", "")
                    val ticker = rawSymbol.substringBefore(".NS")
                    if (ticker.isEmpty()) continue

                    val price = obj.optDouble("regularMarketPrice", Double.NaN)
                    val prevClose = obj.optDouble("regularMarketPreviousClose", Double.NaN)
                    val open = obj.optDouble("regularMarketOpen", price)
                    val high = obj.optDouble("regularMarketDayHigh", price)
                    val low = obj.optDouble("regularMarketDayLow", price)
                    val volume = obj.optLong("regularMarketVolume", 150000L)
                    val time = obj.optLong("regularMarketTime", System.currentTimeMillis() / 1000) * 1000

                    if (price.isNaN() || prevClose.isNaN()) {
                        Log.w("YFinanceService", "Price or previous close not numbers for $ticker")
                        continue
                    }

                    results.add(
                        LiveStockQuote(
                            ticker = ticker,
                            price = price,
                            open = if (open.isNaN()) price else open,
                            high = if (high.isNaN()) price else maxOf(price, high),
                            low = if (low.isNaN()) price else minOf(price, low),
                            volume = volume,
                            prevClose = prevClose,
                            timestamp = time
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.e("YFinanceService", "Exception fetching batch stocks $tickers", e)
        }
        return results
    }
}
