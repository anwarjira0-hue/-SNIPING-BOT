package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_accounts")
data class UserAccountEntity(
    @PrimaryKey val email: String,
    val fullName: String,
    val passwordHash: String,
    val passwordSalt: String,
    val securityQuestion: String,
    val securityAnswerHash: String,
    val createdAtMs: Long
)

@Entity(tableName = "demo_accounts")
data class DemoAccountEntity(
    @PrimaryKey val userEmail: String,
    val balanceUsd: Double,
    val initialCapitalUsd: Double,
    val dailyPnlUsd: Double,
    val dailyPnlDate: String,
    val totalPnlUsd: Double,
    val peakEquityUsd: Double,
    val emergencyLocked: Boolean,
    val autoTradingEnabled: Boolean,
    val selectedMarket: String,
    val selectedTimeframe: String,
    val selectedLotSize: Double
)

@Entity(tableName = "trades")
data class TradeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val userEmail: String,
    val market: String,
    val side: String,
    val lotSize: Double,
    val entryPrice: Double,
    val stopLoss: Double,
    val takeProfit: Double,
    val exitPrice: Double? = null,
    val pnlUsd: Double = 0.0,
    val status: String,
    val closeReason: String,
    val timeframe: String,
    val confidenceScore: Int,
    val isDemo: Boolean = true,
    val openedAtMs: Long,
    val closedAtMs: Long? = null
)

@Entity(tableName = "risk_settings")
data class RiskSettingsEntity(
    @PrimaryKey val userEmail: String,
    val maxDailyLossUsd: Double = 500.0,
    val maxDrawdownPercent: Double = 10.0,
    val riskPercentPerTrade: Double = 1.0,
    val maxOpenTrades: Int = 3,
    val dailyProfitTargetUsd: Double = 1000.0,
    val sessionFilter: String = "ALL_SESSIONS",
    val emergencyProtectionEnabled: Boolean = true
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val userEmail: String,
    val languageCode: String = "en",
    val highContrastDark: Boolean = false,
    val soundNotificationsEnabled: Boolean = true,
    val minAutoConfidence: Int = 70,
    val brokerBackendUrl: String = "",
    val brokerName: String = "OANDA v20 / Kraken Backend",
    val brokerAuthorized: Boolean = false
)
