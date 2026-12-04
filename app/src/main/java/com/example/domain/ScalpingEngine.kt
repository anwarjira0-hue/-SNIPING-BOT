package com.example.domain

import com.example.model.Candle
import com.example.model.IndicatorSnapshot
import com.example.model.ScalpSignal
import com.example.model.SignalAction
import com.example.model.Timeframe
import com.example.model.TradingMarket
import com.example.model.VolatilityRegime
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

interface AiScalpingAdvisor {
    suspend fun generateCommentary(
        market: TradingMarket,
        timeframe: Timeframe,
        action: SignalAction,
        confidenceScore: Int,
        indicators: IndicatorSnapshot,
        entryPrice: Double,
        stopLoss: Double,
        takeProfit: Double
    ): AiCommentaryResult
}

data class AiCommentaryResult(
    val narrative: String,
    val isPlaceholder: Boolean
)

/**
 * Local sample commentary used when Firebase AI Logic is not enabled.
 * All indicator math (RSI, MACD, EMA 9/21/50, ATR, Support/Resistance) is computed live
 * from real market candlesticks; only the natural-language narrative is a local sample.
 */
class LocalSampleAiScalpingAdvisor : AiScalpingAdvisor {
    override suspend fun generateCommentary(
        market: TradingMarket,
        timeframe: Timeframe,
        action: SignalAction,
        confidenceScore: Int,
        indicators: IndicatorSnapshot,
        entryPrice: Double,
        stopLoss: Double,
        takeProfit: Double
    ): AiCommentaryResult {
        val directionLabel = when (action) {
            SignalAction.BUY -> "Bullish scalping setup"
            SignalAction.SELL -> "Bearish scalping setup"
            SignalAction.HOLD -> "Neutral consolidation"
        }
        val text = "[Sample AI Note — Enable Firebase for Gemini AI] $directionLabel on " +
            "${market.symbol} (${timeframe.code}): ${indicators.trendSummary}. " +
            "RSI(14) at ${"%.1f".format(indicators.rsi14)}, MACD hist ${"%.3f".format(indicators.macdHistogram)}, " +
            "pattern '${indicators.candlePattern}', volatility ${indicators.volatilityRegime.name}. " +
            "Confidence $confidenceScore/100. Quantitative estimate only — not financial advice."
        return AiCommentaryResult(narrative = text, isPlaceholder = true)
    }
}

object ScalpingEngine {

    fun calculateIndicators(candles: List<Candle>): IndicatorSnapshot {
        val closes = candles.map { it.close }
        val ema9 = calculateEma(closes, 9)
        val ema21 = calculateEma(closes, 21)
        val ema50 = calculateEma(closes, 50)

        val latestEma9 = ema9.lastOrNull() ?: closes.lastOrNull() ?: 0.0
        val latestEma21 = ema21.lastOrNull() ?: closes.lastOrNull() ?: 0.0
        val latestEma50 = ema50.lastOrNull() ?: closes.lastOrNull() ?: 0.0

        val rsiSeries = calculateRsiSeries(closes, 14)
        val latestRsi = rsiSeries.lastOrNull() ?: 50.0

        val (macdLine, macdSignal, macdHistSeries) = calculateMacd(closes)
        val latestHist = macdHistSeries.lastOrNull() ?: 0.0

        val atr14 = calculateAtr(candles, 14)
        val lastPrice = closes.lastOrNull() ?: 1.0
        val atrPct = if (lastPrice > 0) (atr14 / lastPrice) * 100.0 else 0.0
        val volatilityRegime = when {
            atrPct < 0.04 -> VolatilityRegime.LOW
            atrPct > 0.45 -> VolatilityRegime.HIGH
            else -> VolatilityRegime.NORMAL
        }

        val lookback = candles.takeLast(min(40, candles.size))
        val support = lookback.minOfOrNull { it.low } ?: lastPrice
        val resistance = lookback.maxOfOrNull { it.high } ?: lastPrice

        val pattern = detectCandlestickPattern(candles)
        val trendSummary = when {
            latestEma9 > latestEma21 && latestEma21 > latestEma50 -> "Strong Uptrend (EMA9 > EMA21 > EMA50)"
            latestEma9 < latestEma21 && latestEma21 < latestEma50 -> "Strong Downtrend (EMA9 < EMA21 < EMA50)"
            latestEma9 > latestEma21 -> "Short-Term Bullish Momentum"
            latestEma9 < latestEma21 -> "Short-Term Bearish Momentum"
            else -> "Ranging / Equilibrium"
        }

        return IndicatorSnapshot(
            ema9 = ema9,
            ema21 = ema21,
            ema50 = ema50,
            latestEma9 = latestEma9,
            latestEma21 = latestEma21,
            latestEma50 = latestEma50,
            rsi14 = latestRsi,
            rsiSeries = rsiSeries,
            macdLine = macdLine,
            macdSignal = macdSignal,
            macdHistogram = latestHist,
            macdHistogramSeries = macdHistSeries,
            atr14 = atr14,
            volatilityRegime = volatilityRegime,
            supportLevel = support,
            resistanceLevel = resistance,
            candlePattern = pattern,
            trendSummary = trendSummary
        )
    }

    suspend fun evaluateSignal(
        market: TradingMarket,
        timeframe: Timeframe,
        candles: List<Candle>,
        livePrice: Double,
        advisor: AiScalpingAdvisor
    ): ScalpSignal {
        val ind = calculateIndicators(candles)
        var bullScore = 0
        var bearScore = 0
        val bullets = mutableListOf<String>()

        // 1. EMA Alignment (9 / 21 / 50)
        if (ind.latestEma9 > ind.latestEma21 && ind.latestEma21 > ind.latestEma50) {
            bullScore += 28
            bullets += "Bullish EMA stack (9 > 21 > 50)"
        } else if (ind.latestEma9 < ind.latestEma21 && ind.latestEma21 < ind.latestEma50) {
            bearScore += 28
            bullets += "Bearish EMA stack (9 < 21 < 50)"
        } else if (ind.latestEma9 > ind.latestEma21) {
            bullScore += 15
            bullets += "EMA 9 crossed above EMA 21"
        } else if (ind.latestEma9 < ind.latestEma21) {
            bearScore += 15
            bullets += "EMA 9 crossed below EMA 21"
        }

        // 2. RSI Momentum & Reversal Zones
        when {
            ind.rsi14 in 52.0..68.0 -> {
                bullScore += 20
                bullets += "RSI(14) bullish momentum (${"%.1f".format(ind.rsi14)})"
            }
            ind.rsi14 < 34.0 -> {
                bullScore += 22
                bullets += "RSI(14) oversold rebound zone (${"%.1f".format(ind.rsi14)})"
            }
            ind.rsi14 in 32.0..48.0 -> {
                bearScore += 20
                bullets += "RSI(14) bearish pressure (${"%.1f".format(ind.rsi14)})"
            }
            ind.rsi14 > 68.0 -> {
                bearScore += 22
                bullets += "RSI(14) overbought reversal zone (${"%.1f".format(ind.rsi14)})"
            }
        }

        // 3. MACD Confirmation
        if (ind.macdLine > ind.macdSignal && ind.macdHistogram > 0) {
            bullScore += 22
            bullets += "MACD above signal (+${"%.3f".format(ind.macdHistogram)})"
        } else if (ind.macdLine < ind.macdSignal && ind.macdHistogram < 0) {
            bearScore += 22
            bullets += "MACD below signal (${"%.3f".format(ind.macdHistogram)})"
        }

        // 4. Candlestick Pattern
        when {
            ind.candlePattern.contains("Bullish", ignoreCase = true) ||
                ind.candlePattern.contains("Hammer", ignoreCase = true) -> {
                bullScore += 15
                bullets += "Candle pattern: ${ind.candlePattern}"
            }
            ind.candlePattern.contains("Bearish", ignoreCase = true) ||
                ind.candlePattern.contains("Shooting", ignoreCase = true) -> {
                bearScore += 15
                bullets += "Candle pattern: ${ind.candlePattern}"
            }
            else -> bullets += "Candle pattern: ${ind.candlePattern}"
        }

        // 5. Support / Resistance proximity
        val range = (ind.resistanceLevel - ind.supportLevel).coerceAtLeast(ind.atr14)
        val distToSupport = abs(livePrice - ind.supportLevel) / range
        val distToResistance = abs(ind.resistanceLevel - livePrice) / range
        if (distToSupport < 0.25) {
            bullScore += 12
            bullets += "Price near Support (${"%.2f".format(ind.supportLevel)})"
        } else if (distToResistance < 0.25) {
            bearScore += 12
            bullets += "Price near Resistance (${"%.2f".format(ind.resistanceLevel)})"
        }

        // 6. ATR Volatility Filter
        if (ind.volatilityRegime == VolatilityRegime.LOW) {
            bullScore = (bullScore * 0.75).toInt()
            bearScore = (bearScore * 0.75).toInt()
            bullets += "ATR Filter: Low volatility compression"
        } else if (ind.volatilityRegime == VolatilityRegime.HIGH) {
            bullets += "ATR Filter: Elevated volatility — wider SL applied"
        } else {
            bullets += "ATR Filter: Healthy scalping volatility"
        }

        val diff = abs(bullScore - bearScore)
        val action = when {
            ind.volatilityRegime == VolatilityRegime.LOW && diff < 25 -> SignalAction.HOLD
            bullScore >= 52 && bullScore > bearScore + 10 -> SignalAction.BUY
            bearScore >= 52 && bearScore > bullScore + 10 -> SignalAction.SELL
            else -> SignalAction.HOLD
        }

        val confidence = when (action) {
            SignalAction.BUY -> bullScore.coerceIn(35, 94)
            SignalAction.SELL -> bearScore.coerceIn(35, 94)
            SignalAction.HOLD -> max(bullScore, bearScore).coerceIn(25, 58)
        }

        val safeAtr = ind.atr14.coerceAtLeast(livePrice * 0.0012)
        val slDistance = safeAtr * market.defaultAtrSlMultiplier
        val rrTarget = 2.0
        val tpDistance = slDistance * rrTarget

        val (stopLoss, takeProfit) = when (action) {
            SignalAction.BUY, SignalAction.HOLD -> (livePrice - slDistance) to (livePrice + tpDistance)
            SignalAction.SELL -> (livePrice + slDistance) to (livePrice - tpDistance)
        }

        val commentary = advisor.generateCommentary(
            market = market,
            timeframe = timeframe,
            action = action,
            confidenceScore = confidence,
            indicators = ind,
            entryPrice = livePrice,
            stopLoss = stopLoss,
            takeProfit = takeProfit
        )

        return ScalpSignal(
            market = market,
            timeframe = timeframe,
            action = action,
            entryPrice = livePrice,
            stopLoss = stopLoss,
            takeProfit = takeProfit,
            riskRewardRatio = rrTarget,
            confidenceScore = confidence,
            indicators = ind,
            rationaleBullets = bullets,
            aiNarrative = commentary.narrative,
            isAiPlaceholder = commentary.isPlaceholder,
            generatedAtMs = System.currentTimeMillis()
        )
    }

    private fun calculateEma(values: List<Double>, period: Int): List<Double?> {
        if (values.isEmpty()) return emptyList()
        val result = MutableList<Double?>(values.size) { null }
        if (values.size < period) {
            var running = values.first()
            val k = 2.0 / (period + 1)
            for (i in values.indices) {
                running = values[i] * k + running * (1 - k)
                result[i] = running
            }
            return result
        }
        val sma = values.take(period).average()
        result[period - 1] = sma
        var prev = sma
        val k = 2.0 / (period + 1)
        for (i in period until values.size) {
            val curr = values[i] * k + prev * (1 - k)
            result[i] = curr
            prev = curr
        }
        return result
    }

    private fun calculateRsiSeries(closes: List<Double>, period: Int): List<Double?> {
        val result = MutableList<Double?>(closes.size) { null }
        if (closes.size <= period) return result
        var gainSum = 0.0
        var lossSum = 0.0
        for (i in 1..period) {
            val delta = closes[i] - closes[i - 1]
            if (delta >= 0) gainSum += delta else lossSum += -delta
        }
        var avgGain = gainSum / period
        var avgLoss = lossSum / period
        result[period] = if (avgLoss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + avgGain / avgLoss))

        for (i in (period + 1) until closes.size) {
            val delta = closes[i] - closes[i - 1]
            val gain = if (delta > 0) delta else 0.0
            val loss = if (delta < 0) -delta else 0.0
            avgGain = ((avgGain * (period - 1)) + gain) / period
            avgLoss = ((avgLoss * (period - 1)) + loss) / period
            result[i] = if (avgLoss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + avgGain / avgLoss))
        }
        return result
    }

    private fun calculateMacd(closes: List<Double>): Triple<Double, Double, List<Double?>> {
        val ema12 = calculateEma(closes, 12)
        val ema26 = calculateEma(closes, 26)
        val macdSeries = closes.indices.map { idx ->
            val a = ema12[idx]
            val b = ema26[idx]
            if (a != null && b != null) a - b else null
        }
        val nonNullMacd = macdSeries.filterNotNull()
        if (nonNullMacd.isEmpty()) return Triple(0.0, 0.0, List(closes.size) { null })

        val signalSub = calculateEma(nonNullMacd, 9)
        val histSeries = MutableList<Double?>(closes.size) { null }
        var j = 0
        var latestMacd = 0.0
        var latestSignal = 0.0
        for (i in macdSeries.indices) {
            val m = macdSeries[i]
            if (m != null) {
                val s = signalSub.getOrNull(j)
                if (s != null) {
                    histSeries[i] = m - s
                    latestMacd = m
                    latestSignal = s
                }
                j++
            }
        }
        return Triple(latestMacd, latestSignal, histSeries)
    }

    private fun calculateAtr(candles: List<Candle>, period: Int): Double {
        if (candles.size < 2) return 0.0
        val trs = ArrayList<Double>(candles.size - 1)
        for (i in 1 until candles.size) {
            val c = candles[i]
            val prevClose = candles[i - 1].close
            val tr = max(
                c.high - c.low,
                max(abs(c.high - prevClose), abs(c.low - prevClose))
            )
            trs.add(tr)
        }
        return trs.takeLast(min(period, trs.size)).average()
    }

    private fun detectCandlestickPattern(candles: List<Candle>): String {
        if (candles.size < 2) return "Neutral Bar"
        val prev = candles[candles.size - 2]
        val curr = candles.last()
        val body = abs(curr.close - curr.open)
        val range = (curr.high - curr.low).coerceAtLeast(1e-6)
        val upperWick = curr.high - max(curr.open, curr.close)
        val lowerWick = min(curr.open, curr.close) - curr.low

        return when {
            !prev.isBullish && curr.isBullish &&
                curr.close > prev.open && curr.open <= prev.close -> "Bullish Engulfing"
            prev.isBullish && !curr.isBullish &&
                curr.close < prev.open && curr.open >= prev.close -> "Bearish Engulfing"
            lowerWick > body * 2.0 && upperWick < body * 0.6 -> "Bullish Hammer"
            upperWick > body * 2.0 && lowerWick < body * 0.6 -> "Bearish Shooting Star"
            body < range * 0.12 -> "Doji Indecision"
            curr.isBullish && body > range * 0.65 -> "Bullish Momentum Candle"
            !curr.isBullish && body > range * 0.65 -> "Bearish Momentum Candle"
            curr.isBullish -> "Bullish Continuation"
            else -> "Bearish Continuation"
        }
    }
}
