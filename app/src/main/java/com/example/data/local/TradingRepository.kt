package com.example.data.local

import com.example.model.CloseReason
import com.example.model.Timeframe
import com.example.model.TradeSide
import com.example.model.TradeStats
import com.example.model.TradeStatus
import com.example.model.TradingMarket
import com.example.model.TradingSessionFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

class TradingRepository(private val db: AppDatabase) {
    private val demoDao = db.demoAccountDao()
    private val tradeDao = db.tradeDao()
    private val riskDao = db.riskSettingsDao()
    private val settingsDao = db.appSettingsDao()

    fun observeAccount(email: String): Flow<DemoAccountEntity?> = demoDao.observeAccount(email)
    fun observeTrades(email: String): Flow<List<TradeEntity>> = tradeDao.observeAllTrades(email)
    fun observeRiskSettings(email: String): Flow<RiskSettingsEntity?> = riskDao.observe(email)
    fun observeAppSettings(email: String): Flow<AppSettingsEntity?> = settingsDao.observe(email)

    fun observeStats(email: String): Flow<TradeStats> = observeTrades(email).map { list ->
        val closed = list.filter { it.status == TradeStatus.CLOSED.name }
        if (closed.isEmpty()) return@map TradeStats()
        val wins = closed.count { it.pnlUsd > 0.0 }
        val losses = closed.count { it.pnlUsd <= 0.0 }
        val grossProfit = closed.filter { it.pnlUsd > 0.0 }.sumOf { it.pnlUsd }
        val grossLoss = abs(closed.filter { it.pnlUsd < 0.0 }.sumOf { it.pnlUsd })
        val pf = if (grossLoss > 0.0) grossProfit / grossLoss else if (grossProfit > 0.0) 99.0 else 0.0
        TradeStats(
            totalClosed = closed.size,
            wins = wins,
            losses = losses,
            winRatePercent = (wins.toDouble() / closed.size) * 100.0,
            netProfitUsd = closed.sumOf { it.pnlUsd },
            profitFactor = pf,
            bestTradeUsd = closed.maxOf { it.pnlUsd },
            worstTradeUsd = closed.minOf { it.pnlUsd }
        )
    }

    suspend fun ensureDefaults(email: String) {
        val today = todayUtc()
        if (demoDao.getAccount(email) == null) {
            demoDao.upsert(
                DemoAccountEntity(
                    userEmail = email,
                    balanceUsd = 10_000.0,
                    initialCapitalUsd = 10_000.0,
                    dailyPnlUsd = 0.0,
                    dailyPnlDate = today,
                    totalPnlUsd = 0.0,
                    peakEquityUsd = 10_000.0,
                    emergencyLocked = false,
                    autoTradingEnabled = false,
                    selectedMarket = TradingMarket.XAUUSD.symbol,
                    selectedTimeframe = Timeframe.M5.code,
                    selectedLotSize = 0.05
                )
            )
        }
        if (riskDao.get(email) == null) {
            riskDao.upsert(RiskSettingsEntity(userEmail = email))
        }
        if (settingsDao.get(email) == null) {
            settingsDao.upsert(AppSettingsEntity(userEmail = email))
        }
    }

    suspend fun selectMarketAndTimeframe(email: String, market: TradingMarket, timeframe: Timeframe) {
        val acc = demoDao.getAccount(email) ?: return
        demoDao.upsert(
            acc.copy(
                selectedMarket = market.symbol,
                selectedTimeframe = timeframe.code
            )
        )
    }

    suspend fun updateLotSize(email: String, lotSize: Double): Result<Unit> {
        if (lotSize < 0.01 || lotSize > 50.0) {
            return Result.failure(IllegalArgumentException("Lot size must be between 0.01 and 50.00."))
        }
        val acc = demoDao.getAccount(email) ?: return Result.failure(IllegalStateException("Account missing"))
        demoDao.upsert(acc.copy(selectedLotSize = lotSize))
        return Result.success(Unit)
    }

    suspend fun setAutoTrading(email: String, enabled: Boolean): Result<Unit> {
        val acc = demoDao.getAccount(email) ?: return Result.failure(IllegalStateException("Account missing"))
        if (enabled && acc.emergencyLocked) {
            return Result.failure(IllegalStateException("Emergency STOP lock is active. Reset protection in Risk Settings first."))
        }
        demoDao.upsert(acc.copy(autoTradingEnabled = enabled))
        return Result.success(Unit)
    }

    suspend fun resetDemoCapital(email: String, newCapitalUsd: Double): Result<Unit> {
        if (newCapitalUsd < 100.0 || newCapitalUsd > 1_000_000.0) {
            return Result.failure(IllegalArgumentException("Demo capital must be between $100 and $1,000,000."))
        }
        val acc = demoDao.getAccount(email) ?: return Result.failure(IllegalStateException("Account missing"))
        tradeDao.deleteAllForUser(email)
        demoDao.upsert(
            acc.copy(
                balanceUsd = newCapitalUsd,
                initialCapitalUsd = newCapitalUsd,
                dailyPnlUsd = 0.0,
                dailyPnlDate = todayUtc(),
                totalPnlUsd = 0.0,
                peakEquityUsd = newCapitalUsd,
                emergencyLocked = false,
                autoTradingEnabled = false
            )
        )
        return Result.success(Unit)
    }

    suspend fun clearEmergencyLock(email: String) {
        val acc = demoDao.getAccount(email) ?: return
        demoDao.upsert(acc.copy(emergencyLocked = false))
    }

    suspend fun saveRiskSettings(settings: RiskSettingsEntity): Result<Unit> {
        if (settings.maxDailyLossUsd <= 0 || settings.maxDrawdownPercent <= 0 ||
            settings.riskPercentPerTrade <= 0 || settings.maxOpenTrades !in 1..20 ||
            settings.dailyProfitTargetUsd <= 0
        ) {
            return Result.failure(IllegalArgumentException("All risk parameters must be positive (max open trades 1..20)."))
        }
        riskDao.upsert(settings)
        return Result.success(Unit)
    }

    suspend fun saveAppSettings(settings: AppSettingsEntity) {
        settingsDao.upsert(settings)
    }

    suspend fun openDemoTrade(
        email: String,
        market: TradingMarket,
        side: TradeSide,
        lotSize: Double,
        entryPrice: Double,
        stopLoss: Double,
        takeProfit: Double,
        timeframe: Timeframe,
        confidenceScore: Int
    ): Result<TradeEntity> {
        // Hard safety invariant: NEVER execute a trade without a valid Stop Loss
        if (entryPrice <= 0.0 || stopLoss <= 0.0 || takeProfit <= 0.0) {
            return Result.failure(IllegalArgumentException("Invalid live entry price, Stop Loss, or Take Profit."))
        }
        if (side == TradeSide.BUY && stopLoss >= entryPrice) {
            return Result.failure(IllegalArgumentException("BUY Stop Loss must be strictly below entry price."))
        }
        if (side == TradeSide.SELL && stopLoss <= entryPrice) {
            return Result.failure(IllegalArgumentException("SELL Stop Loss must be strictly above entry price."))
        }
        if (lotSize < 0.01 || lotSize > 50.0) {
            return Result.failure(IllegalArgumentException("Lot size must be between 0.01 and 50.00."))
        }

        val acc = refreshDailyDate(demoDao.getAccount(email) ?: return Result.failure(IllegalStateException("Account missing")))
        val risk = riskDao.get(email) ?: RiskSettingsEntity(userEmail = email)
        val openTrades = tradeDao.getOpenTrades(email)

        if (acc.emergencyLocked) {
            return Result.failure(IllegalStateException("Emergency Account Protection is active."))
        }
        if (acc.balanceUsd <= 0.0) {
            return Result.failure(IllegalStateException("Virtual demo balance is $0. Fund your demo account first."))
        }
        if (openTrades.size >= risk.maxOpenTrades) {
            return Result.failure(IllegalStateException("Max open trades limit (${risk.maxOpenTrades}) reached."))
        }
        if (acc.dailyPnlUsd <= -risk.maxDailyLossUsd) {
            return Result.failure(IllegalStateException("Maximum daily loss ($${"%.2f".format(risk.maxDailyLossUsd)}) reached."))
        }
        if (acc.dailyPnlUsd >= risk.dailyProfitTargetUsd) {
            return Result.failure(IllegalStateException("Daily profit target ($${"%.2f".format(risk.dailyProfitTargetUsd)}) already achieved."))
        }
        if (!isSessionAllowed(TradingSessionFilter.fromName(risk.sessionFilter))) {
            return Result.failure(IllegalStateException("Blocked by trading session filter (${TradingSessionFilter.fromName(risk.sessionFilter).label})."))
        }

        // Check drawdown
        val drawdownPct = if (acc.peakEquityUsd > 0.0) {
            ((acc.peakEquityUsd - acc.balanceUsd) / acc.peakEquityUsd) * 100.0
        } else 0.0
        if (drawdownPct >= risk.maxDrawdownPercent) {
            if (risk.emergencyProtectionEnabled) {
                demoDao.upsert(acc.copy(emergencyLocked = true, autoTradingEnabled = false))
            }
            return Result.failure(IllegalStateException("Max drawdown (${"%.1f".format(risk.maxDrawdownPercent)}%) exceeded."))
        }

        // Check single-trade risk %
        val potentialLossUsd = abs(entryPrice - stopLoss) * lotSize * market.contractSize
        val maxAllowedRiskUsd = acc.balanceUsd * (risk.riskPercentPerTrade / 100.0)
        if (potentialLossUsd > maxAllowedRiskUsd * 1.5) {
            return Result.failure(
                IllegalArgumentException(
                    "Trade SL risk ($${"%.2f".format(potentialLossUsd)}) exceeds your ${"%.1f".format(risk.riskPercentPerTrade)}% limit ($${"%.2f".format(maxAllowedRiskUsd)}). Lower lot size."
                )
            )
        }

        val trade = TradeEntity(
            userEmail = email,
            market = market.symbol,
            side = side.name,
            lotSize = lotSize,
            entryPrice = entryPrice,
            stopLoss = stopLoss,
            takeProfit = takeProfit,
            status = TradeStatus.OPEN.name,
            closeReason = CloseReason.NONE.name,
            timeframe = timeframe.code,
            confidenceScore = confidenceScore,
            isDemo = true,
            openedAtMs = System.currentTimeMillis()
        )
        val id = tradeDao.insert(trade)
        return Result.success(trade.copy(id = id))
    }

    /**
     * Checks live market price against all open demo trades for this market,
     * triggering automatic Stop Loss / Take Profit closes and updating account equity & risk protection.
     * Returns list of close reasons triggered for sound/UI notification.
     */
    suspend fun processLivePriceTick(
        email: String,
        market: TradingMarket,
        livePrice: Double
    ): List<CloseReason> {
        val openTrades = tradeDao.getOpenTrades(email)
        if (openTrades.isEmpty()) return emptyList()

        val acc = refreshDailyDate(demoDao.getAccount(email) ?: return emptyList())
        val risk = riskDao.get(email) ?: RiskSettingsEntity(userEmail = email)

        val triggeredReasons = mutableListOf<CloseReason>()
        var realizedDelta = 0.0
        val toClose = mutableListOf<TradeEntity>()
        var floatingPnlTotal = 0.0

        for (trade in openTrades) {
            if (trade.market != market.symbol) {
                continue
            }
            val side = TradeSide.fromName(trade.side)
            val hitSl = if (side == TradeSide.BUY) livePrice <= trade.stopLoss else livePrice >= trade.stopLoss
            val hitTp = if (side == TradeSide.BUY) livePrice >= trade.takeProfit else livePrice <= trade.takeProfit

            if (hitSl || hitTp) {
                val exit = if (hitTp) trade.takeProfit else trade.stopLoss
                val reason = if (hitTp) CloseReason.TP_HIT else CloseReason.SL_HIT
                val pnl = calculatePnlUsd(market, side, trade.lotSize, trade.entryPrice, exit)
                realizedDelta += pnl
                triggeredReasons += reason
                toClose += trade.copy(
                    exitPrice = exit,
                    pnlUsd = pnl,
                    status = TradeStatus.CLOSED.name,
                    closeReason = reason.name,
                    closedAtMs = System.currentTimeMillis()
                )
            } else {
                floatingPnlTotal += calculatePnlUsd(market, side, trade.lotSize, trade.entryPrice, livePrice)
            }
        }

        if (toClose.isNotEmpty()) {
            tradeDao.updateAll(toClose)
        }

        val newBalance = (acc.balanceUsd + realizedDelta).coerceAtLeast(0.0)
        val newDailyPnl = acc.dailyPnlUsd + realizedDelta
        val newTotalPnl = acc.totalPnlUsd + realizedDelta
        val currentEquity = newBalance + floatingPnlTotal
        val newPeak = maxOf(acc.peakEquityUsd, currentEquity)

        val ddPct = if (newPeak > 0.0) ((newPeak - currentEquity) / newPeak) * 100.0 else 0.0
        val shouldEmergencyLock = risk.emergencyProtectionEnabled &&
            (ddPct >= risk.maxDrawdownPercent || newDailyPnl <= -risk.maxDailyLossUsd)
        val shouldPauseAuto = shouldEmergencyLock || newDailyPnl >= risk.dailyProfitTargetUsd

        if (toClose.isNotEmpty() || newPeak > acc.peakEquityUsd || shouldEmergencyLock) {
            demoDao.upsert(
                acc.copy(
                    balanceUsd = newBalance,
                    dailyPnlUsd = newDailyPnl,
                    totalPnlUsd = newTotalPnl,
                    peakEquityUsd = newPeak,
                    emergencyLocked = acc.emergencyLocked || shouldEmergencyLock,
                    autoTradingEnabled = if (shouldPauseAuto) false else acc.autoTradingEnabled
                )
            )
        }
        return triggeredReasons
    }

    suspend fun closeSingleTrade(
        email: String,
        tradeId: Long,
        currentPrice: Double,
        reason: CloseReason = CloseReason.MANUAL
    ): Result<Double> {
        val trade = tradeDao.getOpenTrades(email).firstOrNull { it.id == tradeId }
            ?: return Result.failure(IllegalArgumentException("Open trade not found."))
        val market = TradingMarket.fromSymbol(trade.market)
        val side = TradeSide.fromName(trade.side)
        val pnl = calculatePnlUsd(market, side, trade.lotSize, trade.entryPrice, currentPrice)

        tradeDao.update(
            trade.copy(
                exitPrice = currentPrice,
                pnlUsd = pnl,
                status = TradeStatus.CLOSED.name,
                closeReason = reason.name,
                closedAtMs = System.currentTimeMillis()
            )
        )

        val acc = refreshDailyDate(demoDao.getAccount(email) ?: return Result.success(pnl))
        val newBalance = (acc.balanceUsd + pnl).coerceAtLeast(0.0)
        demoDao.upsert(
            acc.copy(
                balanceUsd = newBalance,
                dailyPnlUsd = acc.dailyPnlUsd + pnl,
                totalPnlUsd = acc.totalPnlUsd + pnl,
                peakEquityUsd = maxOf(acc.peakEquityUsd, newBalance)
            )
        )
        return Result.success(pnl)
    }

    suspend fun closeAllTrades(
        email: String,
        latestPrices: Map<TradingMarket, Double>,
        reason: CloseReason,
        lockEmergency: Boolean
    ): Result<Int> {
        val openTrades = tradeDao.getOpenTrades(email)
        val acc = refreshDailyDate(demoDao.getAccount(email) ?: return Result.failure(IllegalStateException("Account missing")))

        var totalRealized = 0.0
        val updated = openTrades.map { t ->
            val m = TradingMarket.fromSymbol(t.market)
            val exit = latestPrices[m] ?: t.entryPrice
            val pnl = calculatePnlUsd(m, TradeSide.fromName(t.side), t.lotSize, t.entryPrice, exit)
            totalRealized += pnl
            t.copy(
                exitPrice = exit,
                pnlUsd = pnl,
                status = TradeStatus.CLOSED.name,
                closeReason = reason.name,
                closedAtMs = System.currentTimeMillis()
            )
        }
        if (updated.isNotEmpty()) {
            tradeDao.updateAll(updated)
        }
        val newBalance = (acc.balanceUsd + totalRealized).coerceAtLeast(0.0)
        demoDao.upsert(
            acc.copy(
                balanceUsd = newBalance,
                dailyPnlUsd = acc.dailyPnlUsd + totalRealized,
                totalPnlUsd = acc.totalPnlUsd + totalRealized,
                peakEquityUsd = maxOf(acc.peakEquityUsd, newBalance),
                autoTradingEnabled = if (lockEmergency) false else acc.autoTradingEnabled,
                emergencyLocked = acc.emergencyLocked || lockEmergency
            )
        )
        return Result.success(updated.size)
    }

    fun calculatePnlUsd(
        market: TradingMarket,
        side: TradeSide,
        lotSize: Double,
        entryPrice: Double,
        exitOrLivePrice: Double
    ): Double {
        val diff = if (side == TradeSide.BUY) exitOrLivePrice - entryPrice else entryPrice - exitOrLivePrice
        return diff * lotSize * market.contractSize
    }

    fun isSessionAllowed(filter: TradingSessionFilter): Boolean {
        if (filter == TradingSessionFilter.ALL_SESSIONS) return true
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        return when (filter) {
            TradingSessionFilter.ALL_SESSIONS -> true
            TradingSessionFilter.LONDON_NY_OVERLAP -> hour in 13..16
            TradingSessionFilter.LONDON -> hour in 8..15
            TradingSessionFilter.NEW_YORK -> hour in 13..20
            TradingSessionFilter.ASIAN -> hour in 0..7
        }
    }

    private suspend fun refreshDailyDate(acc: DemoAccountEntity): DemoAccountEntity {
        val today = todayUtc()
        return if (acc.dailyPnlDate != today) {
            val reset = acc.copy(dailyPnlUsd = 0.0, dailyPnlDate = today)
            demoDao.upsert(reset)
            reset
        } else acc
    }

    private fun todayUtc(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date())
    }
}
