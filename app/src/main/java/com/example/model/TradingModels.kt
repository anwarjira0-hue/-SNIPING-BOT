package com.example.model

enum class TradingMarket(
    val symbol: String,
    val displayName: String,
    val subtitle: String,
    val binanceSymbol: String,
    val krakenPair: String,
    val contractSize: Double,
    val priceDecimals: Int,
    val defaultAtrSlMultiplier: Double
) {
    XAUUSD(
        symbol = "XAUUSD",
        displayName = "XAU/USD",
        subtitle = "Spot Gold / US Dollar",
        binanceSymbol = "PAXGUSDT",
        krakenPair = "PAXGUSD",
        contractSize = 100.0, // 1.00 lot = 100 troy oz
        priceDecimals = 2,
        defaultAtrSlMultiplier = 1.5
    ),
    BTCUSD(
        symbol = "BTCUSD",
        displayName = "BTC/USD",
        subtitle = "Bitcoin / US Dollar",
        binanceSymbol = "BTCUSDT",
        krakenPair = "XBTUSD",
        contractSize = 1.0, // 1.00 lot = 1 BTC
        priceDecimals = 2,
        defaultAtrSlMultiplier = 1.6
    );

    companion object {
        fun fromSymbol(raw: String): TradingMarket =
            entries.firstOrNull { it.symbol == raw } ?: XAUUSD
    }
}

enum class Timeframe(
    val code: String,
    val binanceInterval: String,
    val krakenIntervalMinutes: Int,
    val label: String
) {
    M1("M1", "1m", 1, "1 Min"),
    M5("M5", "5m", 5, "5 Min"),
    M15("M15", "15m", 15, "15 Min"),
    M30("M30", "30m", 30, "30 Min"),
    H1("H1", "1h", 60, "1 Hour"),
    H4("H4", "4h", 240, "4 Hours"),
    D1("D1", "1d", 1440, "1 Day");

    companion object {
        fun fromCode(raw: String): Timeframe =
            entries.firstOrNull { it.code == raw } ?: M5
    }
}

data class Candle(
    val openTimeMs: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double
) {
    val isBullish: Boolean get() = close >= open
}

data class LiveMarketQuote(
    val market: TradingMarket,
    val price: Double,
    val bid: Double,
    val ask: Double,
    val change24hPercent: Double,
    val high24h: Double,
    val low24h: Double,
    val sourceName: String,
    val timestampMs: Long
)

enum class TradeSide {
    BUY,
    SELL;

    companion object {
        fun fromName(raw: String): TradeSide =
            entries.firstOrNull { it.name == raw } ?: BUY
    }
}

enum class TradeStatus {
    OPEN,
    CLOSED;

    companion object {
        fun fromName(raw: String): TradeStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class CloseReason(val label: String) {
    NONE("Active"),
    MANUAL("Manual Close"),
    SL_HIT("Stop Loss Hit"),
    TP_HIT("Take Profit Hit"),
    EMERGENCY_STOP("Emergency Stop");

    companion object {
        fun fromName(raw: String): CloseReason =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class SignalAction {
    BUY,
    SELL,
    HOLD
}

enum class VolatilityRegime {
    LOW,
    NORMAL,
    HIGH
}

data class IndicatorSnapshot(
    val ema9: List<Double?>,
    val ema21: List<Double?>,
    val ema50: List<Double?>,
    val latestEma9: Double,
    val latestEma21: Double,
    val latestEma50: Double,
    val rsi14: Double,
    val rsiSeries: List<Double?>,
    val macdLine: Double,
    val macdSignal: Double,
    val macdHistogram: Double,
    val macdHistogramSeries: List<Double?>,
    val atr14: Double,
    val volatilityRegime: VolatilityRegime,
    val supportLevel: Double,
    val resistanceLevel: Double,
    val candlePattern: String,
    val trendSummary: String
)

data class ScalpSignal(
    val market: TradingMarket,
    val timeframe: Timeframe,
    val action: SignalAction,
    val entryPrice: Double,
    val stopLoss: Double,
    val takeProfit: Double,
    val riskRewardRatio: Double,
    val confidenceScore: Int,
    val indicators: IndicatorSnapshot,
    val rationaleBullets: List<String>,
    val aiNarrative: String,
    val isAiPlaceholder: Boolean,
    val generatedAtMs: Long
)

enum class TradingSessionFilter(val label: String) {
    ALL_SESSIONS("24/7 All Sessions"),
    LONDON_NY_OVERLAP("London / NY Overlap (13:00-17:00 UTC)"),
    LONDON("London Session (08:00-16:00 UTC)"),
    NEW_YORK("New York Session (13:00-21:00 UTC)"),
    ASIAN("Asian Session (00:00-08:00 UTC)");

    companion object {
        fun fromName(raw: String): TradingSessionFilter =
            entries.firstOrNull { it.name == raw } ?: ALL_SESSIONS
    }
}

enum class ConnectionStatus {
    CONNECTING,
    CONNECTED,
    DISCONNECTED
}

enum class AppLanguage(val code: String, val displayName: String) {
    ENGLISH("en", "English"),
    AFAAN_OROMO("om", "Afaan Oromoo");

    companion object {
        fun fromCode(code: String): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

data class TradeStats(
    val totalClosed: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val winRatePercent: Double = 0.0,
    val netProfitUsd: Double = 0.0,
    val profitFactor: Double = 0.0,
    val bestTradeUsd: Double = 0.0,
    val worstTradeUsd: Double = 0.0
)

val PRESET_LOT_SIZES = listOf(0.01, 0.02, 0.05, 0.10, 0.20, 0.50, 1.00, 2.00, 5.00)
