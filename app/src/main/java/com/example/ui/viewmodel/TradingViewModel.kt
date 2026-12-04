package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.AppSettingsEntity
import com.example.data.local.AuthRepository
import com.example.data.local.DemoAccountEntity
import com.example.data.local.RiskSettingsEntity
import com.example.data.local.SessionManager
import com.example.data.local.TradeEntity
import com.example.data.local.TradingRepository
import com.example.data.local.UserAccountEntity
import com.example.data.remote.LiveMarketService
import com.example.domain.LocalSampleAiScalpingAdvisor
import com.example.domain.ScalpingEngine
import com.example.model.AppLanguage
import com.example.model.Candle
import com.example.model.CloseReason
import com.example.model.ConnectionStatus
import com.example.model.LiveMarketQuote
import com.example.model.ScalpSignal
import com.example.model.SignalAction
import com.example.model.Timeframe
import com.example.model.TradeSide
import com.example.model.TradeStats
import com.example.model.TradeStatus
import com.example.model.TradingMarket
import com.example.util.SoundEffects
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class AuthUiState(
    val isLoading: Boolean = false,
    val activeEmail: String? = null,
    val activeUser: UserAccountEntity? = null,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val recoveryQuestion: String? = null
)

data class MarketUiState(
    val connectionStatus: ConnectionStatus = ConnectionStatus.CONNECTING,
    val latencyMs: Long = 0L,
    val activeQuote: LiveMarketQuote? = null,
    val quotesByMarket: Map<TradingMarket, LiveMarketQuote> = emptyMap(),
    val candles: List<Candle> = emptyList(),
    val scalpSignal: ScalpSignal? = null,
    val feedError: String? = null,
    val lastUpdatedMs: Long = 0L
)

data class TradingUiState(
    val user: UserAccountEntity? = null,
    val account: DemoAccountEntity? = null,
    val trades: List<TradeEntity> = emptyList(),
    val riskSettings: RiskSettingsEntity = RiskSettingsEntity(userEmail = ""),
    val appSettings: AppSettingsEntity = AppSettingsEntity(userEmail = ""),
    val stats: TradeStats = TradeStats(),
    val marketState: MarketUiState = MarketUiState(),
    val bannerMessage: String? = null,
    val bannerIsError: Boolean = false
) {
    val selectedMarket: TradingMarket
        get() = TradingMarket.fromSymbol(account?.selectedMarket ?: TradingMarket.XAUUSD.symbol)
    val selectedTimeframe: Timeframe
        get() = Timeframe.fromCode(account?.selectedTimeframe ?: Timeframe.M5.code)
    val selectedLotSize: Double
        get() = account?.selectedLotSize ?: 0.05
    val language: AppLanguage
        get() = AppLanguage.fromCode(appSettings.languageCode)

    val openTrades: List<TradeEntity>
        get() = trades.filter { it.status == TradeStatus.OPEN.name }
    val closedTrades: List<TradeEntity>
        get() = trades.filter { it.status == TradeStatus.CLOSED.name }

    val floatingPnlUsd: Double
        get() = openTrades.sumOf { trade ->
            val m = TradingMarket.fromSymbol(trade.market)
            val live = marketState.quotesByMarket[m]?.price ?: trade.entryPrice
            val diff = if (trade.side == TradeSide.BUY.name) live - trade.entryPrice else trade.entryPrice - live
            diff * trade.lotSize * m.contractSize
        }

    val equityUsd: Double
        get() = (account?.balanceUsd ?: 0.0) + floatingPnlUsd
}

class TradingViewModel(
    private val authRepository: AuthRepository,
    private val tradingRepository: TradingRepository,
    private val marketService: LiveMarketService
) : ViewModel() {

    private val aiAdvisor = LocalSampleAiScalpingAdvisor()

    private val _authState = MutableStateFlow(AuthUiState())
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    private val _marketState = MutableStateFlow(MarketUiState())
    private val _banner = MutableStateFlow<Pair<String, Boolean>?>(null)

    private var pollingJob: Job? = null
    private var lastAutoTradeTimestampMs: Long = 0L

    val activeEmailFlow: StateFlow<String?> = authRepository.activeUserEmail
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<TradingUiState> = activeEmailFlow
        .flatMapLatest { email ->
            if (email.isNullOrBlank()) {
                stopMarketPolling()
                flowOf(TradingUiState())
            } else {
                tradingRepository.ensureDefaults(email)
                startMarketPolling(email)
                combine(
                    authRepository.observeUser(email),
                    tradingRepository.observeAccount(email),
                    tradingRepository.observeTrades(email),
                    tradingRepository.observeRiskSettings(email),
                    tradingRepository.observeAppSettings(email),
                    tradingRepository.observeStats(email),
                    _marketState,
                    _banner
                ) { values ->
                    val user = values[0] as UserAccountEntity?
                    val account = values[1] as DemoAccountEntity?
                    @Suppress("UNCHECKED_CAST")
                    val trades = values[2] as List<TradeEntity>
                    val risk = (values[3] as RiskSettingsEntity?) ?: RiskSettingsEntity(userEmail = email)
                    val settings = (values[4] as AppSettingsEntity?) ?: AppSettingsEntity(userEmail = email)
                    val stats = values[5] as TradeStats
                    val mState = values[6] as MarketUiState
                    @Suppress("UNCHECKED_CAST")
                    val banner = values[7] as Pair<String, Boolean>?

                    TradingUiState(
                        user = user,
                        account = account,
                        trades = trades,
                        riskSettings = risk,
                        appSettings = settings,
                        stats = stats,
                        marketState = mState,
                        bannerMessage = banner?.first,
                        bannerIsError = banner?.second ?: false
                    )
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TradingUiState())

    init {
        viewModelScope.launch {
            activeEmailFlow.collect { email ->
                _authState.update { it.copy(activeEmail = email) }
            }
        }
    }

    // --- Authentication ---
    fun clearAuthMessages() {
        _authState.update { it.copy(errorMessage = null, successMessage = null) }
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _authState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            val result = authRepository.login(email, password)
            _authState.update {
                if (result.isSuccess) {
                    it.copy(isLoading = false, activeUser = result.getOrNull(), errorMessage = null)
                } else {
                    it.copy(isLoading = false, errorMessage = result.exceptionOrNull()?.message ?: "Login failed.")
                }
            }
        }
    }

    fun register(
        fullName: String,
        email: String,
        password: String,
        securityQuestion: String,
        securityAnswer: String,
        initialDemoCapitalUsd: Double
    ) {
        viewModelScope.launch {
            _authState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            val result = authRepository.register(
                fullName = fullName,
                email = email,
                password = password,
                securityQuestion = securityQuestion,
                securityAnswer = securityAnswer,
                initialDemoCapitalUsd = initialDemoCapitalUsd
            )
            _authState.update {
                if (result.isSuccess) {
                    it.copy(isLoading = false, activeUser = result.getOrNull(), errorMessage = null)
                } else {
                    it.copy(isLoading = false, errorMessage = result.exceptionOrNull()?.message ?: "Registration failed.")
                }
            }
        }
    }

    fun lookupRecoveryQuestion(email: String) {
        viewModelScope.launch {
            _authState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            val res = authRepository.getSecurityQuestion(email)
            _authState.update {
                if (res.isSuccess) {
                    it.copy(isLoading = false, recoveryQuestion = res.getOrNull())
                } else {
                    it.copy(isLoading = false, recoveryQuestion = null, errorMessage = res.exceptionOrNull()?.message)
                }
            }
        }
    }

    fun resetPassword(email: String, securityAnswer: String, newPassword: String) {
        viewModelScope.launch {
            _authState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            val res = authRepository.resetPassword(email, securityAnswer, newPassword)
            _authState.update {
                if (res.isSuccess) {
                    it.copy(
                        isLoading = false,
                        recoveryQuestion = null,
                        successMessage = "Password updated. You can now sign in."
                    )
                } else {
                    it.copy(isLoading = false, errorMessage = res.exceptionOrNull()?.message)
                }
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            stopMarketPolling()
            authRepository.logout()
            _authState.update { AuthUiState() }
        }
    }

    // --- Live Market Polling & Auto-Trading ---
    private fun startMarketPolling(email: String) {
        if (pollingJob?.isActive == true) return
        pollingJob = viewModelScope.launch {
            while (isActive) {
                refreshMarketOnce(email)
                delay(4000L)
            }
        }
    }

    private fun stopMarketPolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    fun refreshNow() {
        val email = activeEmailFlow.value ?: return
        viewModelScope.launch {
            _marketState.update { it.copy(connectionStatus = ConnectionStatus.CONNECTING) }
            refreshMarketOnce(email)
        }
    }

    private suspend fun refreshMarketOnce(email: String) {
        val currentAcc = uiState.value.account
        val market = TradingMarket.fromSymbol(currentAcc?.selectedMarket ?: TradingMarket.XAUUSD.symbol)
        val timeframe = Timeframe.fromCode(currentAcc?.selectedTimeframe ?: Timeframe.M5.code)
        val otherMarket = if (market == TradingMarket.XAUUSD) TradingMarket.BTCUSD else TradingMarket.XAUUSD

        val primaryResult = marketService.fetchMarketData(market, timeframe, limit = 100)
        val secondaryResult = marketService.fetchMarketData(otherMarket, Timeframe.M5, limit = 20)

        if (primaryResult.isFailure) {
            _marketState.update {
                it.copy(
                    connectionStatus = ConnectionStatus.DISCONNECTED,
                    feedError = primaryResult.exceptionOrNull()?.message ?: "Live market feed offline"
                )
            }
            return
        }

        val payload = primaryResult.getOrThrow()
        val quotesMap = buildMap {
            put(market, payload.quote)
            secondaryResult.getOrNull()?.let { put(otherMarket, it.quote) }
        }

        val signal = ScalpingEngine.evaluateSignal(
            market = market,
            timeframe = timeframe,
            candles = payload.candles,
            livePrice = payload.quote.price,
            advisor = aiAdvisor
        )

        _marketState.update {
            it.copy(
                connectionStatus = ConnectionStatus.CONNECTED,
                latencyMs = payload.latencyMs,
                activeQuote = payload.quote,
                quotesByMarket = quotesMap,
                candles = payload.candles,
                scalpSignal = signal,
                feedError = null,
                lastUpdatedMs = System.currentTimeMillis()
            )
        }

        // Evaluate SL/TP triggers on all open trades across fetched quotes
        val soundOn = uiState.value.appSettings.soundNotificationsEnabled
        quotesMap.forEach { (m, q) ->
            val triggers = tradingRepository.processLivePriceTick(email, m, q.price)
            if (triggers.isNotEmpty()) {
                val tpHit = triggers.any { it == CloseReason.TP_HIT }
                if (soundOn) {
                    if (tpHit) SoundEffects.playTakeProfit() else SoundEffects.playStopLossOrAlert()
                }
                showBanner(
                    if (tpHit) "Take Profit hit on ${m.symbol}!" else "Stop Loss triggered on ${m.symbol}.",
                    isError = !tpHit
                )
            }
        }

        // Evaluate Auto Trading
        val latestAccount = uiState.value.account
        val appSettings = uiState.value.appSettings
        if (latestAccount?.autoTradingEnabled == true && !latestAccount.emergencyLocked) {
            val now = System.currentTimeMillis()
            val cooldownElapsed = now - lastAutoTradeTimestampMs > 25_000L
            if (cooldownElapsed &&
                signal.action != SignalAction.HOLD &&
                signal.confidenceScore >= appSettings.minAutoConfidence
            ) {
                val side = if (signal.action == SignalAction.BUY) TradeSide.BUY else TradeSide.SELL
                val res = tradingRepository.openDemoTrade(
                    email = email,
                    market = market,
                    side = side,
                    lotSize = latestAccount.selectedLotSize,
                    entryPrice = signal.entryPrice,
                    stopLoss = signal.stopLoss,
                    takeProfit = signal.takeProfit,
                    timeframe = timeframe,
                    confidenceScore = signal.confidenceScore
                )
                if (res.isSuccess) {
                    lastAutoTradeTimestampMs = now
                    if (soundOn) SoundEffects.playOrderExecuted()
                    showBanner(
                        "Auto Bot opened ${side.name} ${latestAccount.selectedLotSize} ${market.symbol} @ ${"%.2f".format(signal.entryPrice)}",
                        isError = false
                    )
                }
            }
        }
    }

    // --- Trading Actions ---
    fun selectMarket(market: TradingMarket) {
        val email = activeEmailFlow.value ?: return
        val tf = uiState.value.selectedTimeframe
        viewModelScope.launch {
            tradingRepository.selectMarketAndTimeframe(email, market, tf)
            _marketState.update { it.copy(connectionStatus = ConnectionStatus.CONNECTING) }
            refreshMarketOnce(email)
        }
    }

    fun selectTimeframe(timeframe: Timeframe) {
        val email = activeEmailFlow.value ?: return
        val market = uiState.value.selectedMarket
        viewModelScope.launch {
            tradingRepository.selectMarketAndTimeframe(email, market, timeframe)
            _marketState.update { it.copy(connectionStatus = ConnectionStatus.CONNECTING) }
            refreshMarketOnce(email)
        }
    }

    fun setLotSize(lot: Double) {
        val email = activeEmailFlow.value ?: return
        viewModelScope.launch {
            val res = tradingRepository.updateLotSize(email, lot)
            if (res.isFailure) {
                showBanner(res.exceptionOrNull()?.message ?: "Invalid lot size", isError = true)
            }
        }
    }

    fun toggleAutoTrading(enabled: Boolean) {
        val email = activeEmailFlow.value ?: return
        viewModelScope.launch {
            val res = tradingRepository.setAutoTrading(email, enabled)
            if (res.isFailure) {
                showBanner(res.exceptionOrNull()?.message ?: "Cannot enable Auto Trading", isError = true)
            } else {
                showBanner(
                    if (enabled) "Auto Trading Armed (Demo Mode)" else "Auto Trading Paused",
                    isError = false
                )
            }
        }
    }

    fun executeManualOrder(side: TradeSide, customStopLoss: Double? = null, customTakeProfit: Double? = null) {
        val email = activeEmailFlow.value ?: return
        val mState = _marketState.value
        val quote = mState.activeQuote
        val signal = mState.scalpSignal
        if (quote == null || mState.connectionStatus == ConnectionStatus.DISCONNECTED) {
            showBanner("Cannot execute trade: live market feed is offline.", isError = true)
            return
        }
        val entry = quote.price
        val atr = signal?.indicators?.atr14?.coerceAtLeast(entry * 0.0012) ?: (entry * 0.002)
        val slDist = atr * uiState.value.selectedMarket.defaultAtrSlMultiplier
        val defaultSl = if (side == TradeSide.BUY) entry - slDist else entry + slDist
        val defaultTp = if (side == TradeSide.BUY) entry + slDist * 2.0 else entry - slDist * 2.0

        val finalSl = customStopLoss ?: defaultSl
        val finalTp = customTakeProfit ?: defaultTp

        viewModelScope.launch {
            val res = tradingRepository.openDemoTrade(
                email = email,
                market = uiState.value.selectedMarket,
                side = side,
                lotSize = uiState.value.selectedLotSize,
                entryPrice = entry,
                stopLoss = finalSl,
                takeProfit = finalTp,
                timeframe = uiState.value.selectedTimeframe,
                confidenceScore = signal?.confidenceScore ?: 50
            )
            if (res.isSuccess) {
                if (uiState.value.appSettings.soundNotificationsEnabled) SoundEffects.playOrderExecuted()
                showBanner(
                    "Demo ${side.name} ${uiState.value.selectedLotSize} ${uiState.value.selectedMarket.symbol} @ ${"%.2f".format(entry)}",
                    isError = false
                )
            } else {
                showBanner(res.exceptionOrNull()?.message ?: "Order rejected by risk engine", isError = true)
            }
        }
    }

    fun closeTrade(tradeId: Long) {
        val email = activeEmailFlow.value ?: return
        val trade = uiState.value.openTrades.firstOrNull { it.id == tradeId } ?: return
        val market = TradingMarket.fromSymbol(trade.market)
        val price = _marketState.value.quotesByMarket[market]?.price
        if (price == null) {
            showBanner("Live price unavailable for ${market.symbol}. Reconnect feed first.", isError = true)
            return
        }
        viewModelScope.launch {
            val res = tradingRepository.closeSingleTrade(email, tradeId, price)
            if (res.isSuccess) {
                val pnl = res.getOrNull() ?: 0.0
                if (uiState.value.appSettings.soundNotificationsEnabled) {
                    if (pnl >= 0) SoundEffects.playTakeProfit() else SoundEffects.playStopLossOrAlert()
                }
                showBanner("Closed ${market.symbol} trade (${if (pnl >= 0) "+" else ""}$${"%.2f".format(pnl)})", isError = pnl < 0)
            }
        }
    }

    fun closeAllTrades() {
        val email = activeEmailFlow.value ?: return
        val quotes = _marketState.value.quotesByMarket.mapValues { it.value.price }
        viewModelScope.launch {
            val res = tradingRepository.closeAllTrades(email, quotes, CloseReason.MANUAL, lockEmergency = false)
            val count = res.getOrNull() ?: 0
            if (uiState.value.appSettings.soundNotificationsEnabled) SoundEffects.playOrderExecuted()
            showBanner("Closed $count open demo trade(s).", isError = false)
        }
    }

    fun emergencyStop() {
        val email = activeEmailFlow.value ?: return
        val quotes = _marketState.value.quotesByMarket.mapValues { it.value.price }
        viewModelScope.launch {
            tradingRepository.closeAllTrades(email, quotes, CloseReason.EMERGENCY_STOP, lockEmergency = true)
            if (uiState.value.appSettings.soundNotificationsEnabled) SoundEffects.playStopLossOrAlert()
            showBanner("EMERGENCY STOP triggered: Auto-trading halted & all positions closed.", isError = true)
        }
    }

    fun clearEmergencyLock() {
        val email = activeEmailFlow.value ?: return
        viewModelScope.launch {
            tradingRepository.clearEmergencyLock(email)
            showBanner("Emergency account lock cleared.", isError = false)
        }
    }

    fun resetDemoCapital(amountUsd: Double) {
        val email = activeEmailFlow.value ?: return
        viewModelScope.launch {
            val res = tradingRepository.resetDemoCapital(email, amountUsd)
            if (res.isSuccess) {
                showBanner("Virtual demo capital reset to $${"%.2f".format(amountUsd)}.", isError = false)
            } else {
                showBanner(res.exceptionOrNull()?.message ?: "Invalid capital amount", isError = true)
            }
        }
    }

    fun saveRiskSettings(settings: RiskSettingsEntity) {
        viewModelScope.launch {
            val res = tradingRepository.saveRiskSettings(settings)
            if (res.isSuccess) {
                showBanner("Risk management rules saved.", isError = false)
            } else {
                showBanner(res.exceptionOrNull()?.message ?: "Invalid risk settings", isError = true)
            }
        }
    }

    fun updateAppSettings(settings: AppSettingsEntity) {
        viewModelScope.launch {
            tradingRepository.saveAppSettings(settings)
        }
    }

    fun dismissBanner() {
        _banner.value = null
    }

    private fun showBanner(msg: String, isError: Boolean) {
        _banner.value = msg to isError
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val appCtx = context.applicationContext
            val db = AppDatabase.getInstance(appCtx)
            val session = SessionManager(appCtx)
            return TradingViewModel(
                authRepository = AuthRepository(db, session),
                tradingRepository = TradingRepository(db),
                marketService = LiveMarketService()
            ) as T
        }
    }
}
