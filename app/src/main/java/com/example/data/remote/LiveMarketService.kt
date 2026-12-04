package com.example.data.remote

import com.example.model.Candle
import com.example.model.LiveMarketQuote
import com.example.model.Timeframe
import com.example.model.TradingMarket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class MarketFeedPayload(
    val quote: LiveMarketQuote,
    val candles: List<Candle>,
    val latencyMs: Long
)

class LiveMarketService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun fetchMarketData(
        market: TradingMarket,
        timeframe: Timeframe,
        limit: Int = 120
    ): Result<MarketFeedPayload> = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        // Primary: Binance official public market data mirror (no API key required)
        val binanceResult = runCatching {
            fetchFromBinanceVision(market, timeframe, limit, startMs)
        }
        if (binanceResult.isSuccess) return@withContext binanceResult

        // Fallback: Kraken public market data API (no API key required)
        val krakenResult = runCatching {
            fetchFromKraken(market, timeframe, limit, startMs)
        }
        if (krakenResult.isSuccess) return@withContext krakenResult

        val primaryErr = binanceResult.exceptionOrNull()?.message ?: "Binance feed unavailable"
        val fallbackErr = krakenResult.exceptionOrNull()?.message ?: "Kraken feed unavailable"
        Result.failure(IllegalStateException("Live market feeds unreachable ($primaryErr; $fallbackErr)"))
    }

    private fun fetchFromBinanceVision(
        market: TradingMarket,
        timeframe: Timeframe,
        limit: Int,
        startMs: Long
    ): MarketFeedPayload {
        val symbol = market.binanceSymbol
        val klineUrl = "https://data-api.binance.vision/api/v3/klines?symbol=$symbol&interval=${timeframe.binanceInterval}&limit=$limit"
        val tickerUrl = "https://data-api.binance.vision/api/v3/ticker/24hr?symbol=$symbol"

        val klinesBody = executeGet(klineUrl)
        val klinesJson = JSONArray(klinesBody)
        val candles = ArrayList<Candle>(klinesJson.length())
        for (i in 0 until klinesJson.length()) {
            val row = klinesJson.getJSONArray(i)
            candles.add(
                Candle(
                    openTimeMs = row.getLong(0),
                    open = row.getString(1).toDouble(),
                    high = row.getString(2).toDouble(),
                    low = row.getString(3).toDouble(),
                    close = row.getString(4).toDouble(),
                    volume = row.getString(5).toDouble()
                )
            )
        }
        require(candles.isNotEmpty()) { "Empty candlestick response" }

        val tickerBody = executeGet(tickerUrl)
        val tickerJson = JSONObject(tickerBody)
        val lastPrice = tickerJson.getString("lastPrice").toDouble()
        val bidPrice = tickerJson.optString("bidPrice").toDoubleOrNull()?.takeIf { it > 0 } ?: lastPrice
        val askPrice = tickerJson.optString("askPrice").toDoubleOrNull()?.takeIf { it > 0 } ?: lastPrice
        val changePct = tickerJson.optString("priceChangePercent").toDoubleOrNull() ?: 0.0
        val high24h = tickerJson.optString("highPrice").toDoubleOrNull() ?: candles.maxOf { it.high }
        val low24h = tickerJson.optString("lowPrice").toDoubleOrNull() ?: candles.minOf { it.low }

        val now = System.currentTimeMillis()
        val quote = LiveMarketQuote(
            market = market,
            price = lastPrice,
            bid = bidPrice,
            ask = askPrice,
            change24hPercent = changePct,
            high24h = high24h,
            low24h = low24h,
            sourceName = if (market == TradingMarket.XAUUSD) "Binance PAXG/USD Spot" else "Binance BTC/USD Spot",
            timestampMs = now
        )
        return MarketFeedPayload(
            quote = quote,
            candles = candles,
            latencyMs = (now - startMs).coerceAtLeast(1L)
        )
    }

    private fun fetchFromKraken(
        market: TradingMarket,
        timeframe: Timeframe,
        limit: Int,
        startMs: Long
    ): MarketFeedPayload {
        val pair = market.krakenPair
        val ohlcUrl = "https://api.kraken.com/0/public/OHLC?pair=$pair&interval=${timeframe.krakenIntervalMinutes}"
        val tickerUrl = "https://api.kraken.com/0/public/Ticker?pair=$pair"

        val ohlcRoot = JSONObject(executeGet(ohlcUrl))
        val ohlcErrors = ohlcRoot.optJSONArray("error")
        if (ohlcErrors != null && ohlcErrors.length() > 0) {
            throw IllegalStateException(ohlcErrors.getString(0))
        }
        val resultObj = ohlcRoot.getJSONObject("result")
        val pairKey = resultObj.keys().asSequence().firstOrNull { it != "last" }
            ?: throw IllegalStateException("Kraken OHLC pair missing")
        val rawCandles = resultObj.getJSONArray(pairKey)
        val startIdx = (rawCandles.length() - limit).coerceAtLeast(0)
        val candles = ArrayList<Candle>()
        for (i in startIdx until rawCandles.length()) {
            val row = rawCandles.getJSONArray(i)
            candles.add(
                Candle(
                    openTimeMs = row.getLong(0) * 1000L,
                    open = row.getString(1).toDouble(),
                    high = row.getString(2).toDouble(),
                    low = row.getString(3).toDouble(),
                    close = row.getString(4).toDouble(),
                    volume = row.getString(6).toDouble()
                )
            )
        }
        require(candles.isNotEmpty()) { "Kraken returned no candles" }

        val tickerRoot = JSONObject(executeGet(tickerUrl))
        val tickerRes = tickerRoot.getJSONObject("result")
        val tickerKey = tickerRes.keys().asSequence().firstOrNull()
            ?: throw IllegalStateException("Kraken ticker missing")
        val t = tickerRes.getJSONObject(tickerKey)
        val lastPrice = t.getJSONArray("c").getString(0).toDouble()
        val askPrice = t.getJSONArray("a").getString(0).toDouble()
        val bidPrice = t.getJSONArray("b").getString(0).toDouble()
        val openToday = t.getString("o").toDouble()
        val high24h = t.getJSONArray("h").getString(1).toDouble()
        val low24h = t.getJSONArray("l").getString(1).toDouble()
        val changePct = if (openToday > 0) ((lastPrice - openToday) / openToday) * 100.0 else 0.0

        val now = System.currentTimeMillis()
        val quote = LiveMarketQuote(
            market = market,
            price = lastPrice,
            bid = bidPrice,
            ask = askPrice,
            change24hPercent = changePct,
            high24h = high24h,
            low24h = low24h,
            sourceName = "Kraken Public Feed",
            timestampMs = now
        )
        return MarketFeedPayload(
            quote = quote,
            candles = candles,
            latencyMs = (now - startMs).coerceAtLeast(1L)
        )
    }

    private fun executeGet(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "AIScalpingBot-Android/1.0")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP ${resp.code}")
            }
            return resp.body?.string() ?: throw IllegalStateException("Empty body")
        }
    }
}
