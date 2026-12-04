package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.TradeEntity
import com.example.model.ConnectionStatus
import com.example.model.PRESET_LOT_SIZES
import com.example.model.SignalAction
import com.example.model.Timeframe
import com.example.model.TradeSide
import com.example.model.TradingMarket
import com.example.ui.components.LiveCandlestickChart
import com.example.ui.localization.UiStrings
import com.example.ui.theme.BearishContainer
import com.example.ui.theme.BearishCrimson
import com.example.ui.theme.BullishContainer
import com.example.ui.theme.BullishEmerald
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldOnPrimary
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.TradingUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    state: TradingUiState,
    strings: UiStrings,
    onSelectMarket: (TradingMarket) -> Unit,
    onSelectTimeframe: (Timeframe) -> Unit,
    onSetLotSize: (Double) -> Unit,
    onToggleAutoTrading: (Boolean) -> Unit,
    onManualBuy: (Double?, Double?) -> Unit,
    onManualSell: (Double?, Double?) -> Unit,
    onCloseTrade: (Long) -> Unit,
    onCloseAllTrades: () -> Unit,
    onEmergencyStop: () -> Unit,
    onClearEmergencyLock: () -> Unit,
    onRefreshMarket: () -> Unit,
    onOpenChartTab: () -> Unit,
    onOpenBrokerSettings: () -> Unit
) {
    var showRealModeDialog by remember { mutableStateOf(false) }
    var showCustomLotDialog by remember { mutableStateOf(false) }
    var customLotInput by remember(state.selectedLotSize) {
        mutableStateOf("%.2f".format(state.selectedLotSize))
    }
    var customSlText by remember { mutableStateOf("") }
    var customTpText by remember { mutableStateOf("") }

    val mState = state.marketState
    val activeQuote = mState.activeQuote
    val activeMarket = state.selectedMarket
    val acc = state.account
    val signal = mState.scalpSignal

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Mode & Connection Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ModePill(
                        text = strings.demoBadge,
                        color = GoldBright,
                        bg = GoldContainer,
                        onClick = { showRealModeDialog = true }
                    )
                }

                val connColor = when (mState.connectionStatus) {
                    ConnectionStatus.CONNECTED -> BullishEmerald
                    ConnectionStatus.CONNECTING -> WarningAmber
                    ConnectionStatus.DISCONNECTED -> BearishCrimson
                }
                val connLabel = when (mState.connectionStatus) {
                    ConnectionStatus.CONNECTED -> "${strings.connectionLive} ${mState.latencyMs}ms"
                    ConnectionStatus.CONNECTING -> strings.connectionSyncing
                    ConnectionStatus.DISCONNECTED -> strings.connectionOffline
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(ObsidianCard)
                        .border(1.dp, connColor.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                        .clickable { onRefreshMarket() }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(connColor)
                    )
                    Text(
                        text = connLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = connColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Real Account Disabled Notice Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianSurface)
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
                    .clickable { showRealModeDialog = true }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(16.dp))
                    Text(
                        text = strings.realDisabledBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = WarningAmber
                    )
                }
                Text("Details", style = MaterialTheme.typography.labelSmall, color = GoldPrimary)
            }

            // Emergency Lock Banner
            AnimatedVisibility(visible = acc?.emergencyLocked == true) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = BearishContainer),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, BearishCrimson, RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = BearishCrimson)
                            Text(
                                text = "Emergency Protection Active. Trading paused to protect account.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                        }
                        TextButton(onClick = onClearEmergencyLock) {
                            Text("Unlock", color = GoldBright, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Offline / Feed Error Banner
            AnimatedVisibility(visible = mState.feedError != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = BearishContainer),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Live market feed unavailable: ${mState.feedError}",
                            color = BearishCrimson,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onRefreshMarket) {
                            Icon(Icons.Default.Refresh, contentDescription = "Retry live feed", tint = GoldBright)
                        }
                    }
                }
            }

            // Portfolio Metrics Gold Card
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(listOf(GoldPrimary.copy(alpha = 0.7f), ObsidianBorder)),
                        shape = RoundedCornerShape(20.dp)
                    )
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(strings.equity, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            Text(
                                text = "$${"%,.2f".format(state.equityUsd)}",
                                style = MaterialTheme.typography.displayLarge,
                                color = GoldBright
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(strings.balance, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            Text(
                                text = "$${"%,.2f".format(acc?.balanceUsd ?: 0.0)}",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricTile(
                            label = strings.dailyPnl,
                            value = formatSignedUsd(acc?.dailyPnlUsd ?: 0.0),
                            valueColor = if ((acc?.dailyPnlUsd ?: 0.0) >= 0) BullishEmerald else BearishCrimson,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = strings.totalProfit,
                            value = formatSignedUsd(acc?.totalPnlUsd ?: 0.0),
                            valueColor = if ((acc?.totalPnlUsd ?: 0.0) >= 0) BullishEmerald else BearishCrimson,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricTile(
                            label = strings.openTrades,
                            value = "${state.openTrades.size} / ${state.riskSettings.maxOpenTrades}",
                            valueColor = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = strings.winRate,
                            value = "${"%.1f".format(state.stats.winRatePercent)}%",
                            valueColor = GoldPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = strings.marketStatus,
                            value = if (mState.connectionStatus == ConnectionStatus.CONNECTED) "OPEN" else "WAIT",
                            valueColor = if (mState.connectionStatus == ConnectionStatus.CONNECTED) BullishEmerald else WarningAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // ONLY XAUUSD & BTCUSD Market Selector Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TradingMarket.entries.forEach { market ->
                    val quote = mState.quotesByMarket[market]
                    val selected = activeMarket == market
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) GoldContainer else ObsidianCard
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .border(
                                1.dp,
                                if (selected) GoldPrimary else ObsidianBorder,
                                RoundedCornerShape(16.dp)
                            )
                            .clickable { onSelectMarket(market) }
                            .testTag("market_card_${market.symbol}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = market.symbol,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (selected) GoldBright else TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                if (quote != null) {
                                    val chg = quote.change24hPercent
                                    Text(
                                        text = "${if (chg >= 0) "+" else ""}${"%.2f".format(chg)}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (chg >= 0) BullishEmerald else BearishCrimson
                                    )
                                }
                            }
                            Text(
                                text = quote?.let { "$${"%,.2f".format(it.price)}" } ?: "Loading...",
                                style = MaterialTheme.typography.headlineSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = quote?.sourceName ?: market.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Timeframes (M1, M5, M15, M30, H1, H4, D1)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Timeframe.entries.forEach { tf ->
                    FilterChip(
                        selected = state.selectedTimeframe == tf,
                        onClick = { onSelectTimeframe(tf) },
                        label = { Text(tf.code, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GoldPrimary,
                            selectedLabelColor = GoldOnPrimary,
                            containerColor = ObsidianCard,
                            labelColor = TextSecondary
                        ),
                        modifier = Modifier.testTag("tf_chip_${tf.code}")
                    )
                }
            }

            // Compact Live Candlestick Chart + Tap to Expand
            Box(modifier = Modifier.fillMaxWidth()) {
                val firstOpen = state.openTrades.firstOrNull { it.market == activeMarket.symbol }
                LiveCandlestickChart(
                    market = activeMarket,
                    timeframe = state.selectedTimeframe,
                    candles = mState.candles,
                    signal = signal,
                    activeEntryPrice = firstOpen?.entryPrice,
                    activeStopLoss = firstOpen?.stopLoss,
                    activeTakeProfit = firstOpen?.takeProfit,
                    compact = true
                )
                TextButton(
                    onClick = onOpenChartTab,
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 6.dp)
                ) {
                    Text("Full Chart →", color = GoldBright, style = MaterialTheme.typography.labelSmall)
                }
            }

            // AI Signal Strip
            if (signal != null) {
                val sigColor = when (signal.action) {
                    SignalAction.BUY -> BullishEmerald
                    SignalAction.SELL -> BearishCrimson
                    SignalAction.HOLD -> GoldPrimary
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, sigColor.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "AI SIGNAL: ${signal.action.name} (${signal.confidenceScore}% conf.)",
                                style = MaterialTheme.typography.titleMedium,
                                color = sigColor,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Entry ${"%.2f".format(signal.entryPrice)} • SL ${"%.2f".format(signal.stopLoss)} • TP ${"%.2f".format(signal.takeProfit)} (1:${"%.1f".format(signal.riskRewardRatio)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Text(
                            text = "RSI ${"%.0f".format(signal.indicators.rsi14)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = GoldBright
                        )
                    }
                }
            }

            // Lot Size Selector + Custom Input
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${strings.lotSize}: ${"%.2f".format(state.selectedLotSize)} lots",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        TextButton(
                            onClick = { showCustomLotDialog = true },
                            modifier = Modifier.testTag("custom_lot_button")
                        ) {
                            Text(strings.customLot, color = GoldPrimary)
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PRESET_LOT_SIZES.forEach { lot ->
                            val selected = kotlin.math.abs(state.selectedLotSize - lot) < 0.0001
                            FilterChip(
                                selected = selected,
                                onClick = { onSetLotSize(lot) },
                                label = { Text("%.2f".format(lot), style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GoldContainer,
                                    selectedLabelColor = GoldBright
                                ),
                                modifier = Modifier.testTag("lot_chip_$lot")
                            )
                        }
                    }

                    // Optional custom SL / TP override inputs
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customSlText,
                            onValueChange = { customSlText = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("Auto SL (or custom)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = customTpText,
                            onValueChange = { customTpText = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("Auto TP (or custom)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Auto Trading & Execution Controls
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = null, tint = GoldPrimary)
                            Column {
                                Text(strings.autoTrading, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    text = if (acc?.autoTradingEnabled == true) "Armed • Monitoring ${activeMarket.symbol} (${state.selectedTimeframe.code})" else "Paused • Manual execution ready",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        Switch(
                            checked = acc?.autoTradingEnabled == true,
                            onCheckedChange = onToggleAutoTrading,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = GoldOnPrimary,
                                checkedTrackColor = GoldPrimary
                            ),
                            modifier = Modifier.testTag("auto_trading_switch")
                        )
                    }

                    // BUY / SELL buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                onManualBuy(customSlText.toDoubleOrNull(), customTpText.toDoubleOrNull())
                            },
                            enabled = activeQuote != null && mState.connectionStatus != ConnectionStatus.DISCONNECTED,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BullishEmerald,
                                contentColor = ObsidianBlack
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(52.dp).testTag("manual_buy_button")
                        ) {
                            Icon(Icons.Default.TrendingUp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.manualBuy, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                onManualSell(customSlText.toDoubleOrNull(), customTpText.toDoubleOrNull())
                            },
                            enabled = activeQuote != null && mState.connectionStatus != ConnectionStatus.DISCONNECTED,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BearishCrimson,
                                contentColor = TextPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(52.dp).testTag("manual_sell_button")
                        ) {
                            Icon(Icons.Default.TrendingDown, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.manualSell, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Close All & Emergency Stop
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onCloseAllTrades,
                            enabled = state.openTrades.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("close_all_button")
                        ) {
                            Text("${strings.closeAll} (${state.openTrades.size})", color = TextPrimary)
                        }

                        Button(
                            onClick = onEmergencyStop,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BearishContainer,
                                contentColor = BearishCrimson
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .border(1.dp, BearishCrimson, RoundedCornerShape(14.dp))
                                .testTag("emergency_stop_button")
                        ) {
                            Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.emergencyStop, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Open Trades List
            if (state.openTrades.isNotEmpty()) {
                Text(
                    text = "Active Demo Positions (${state.openTrades.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = GoldBright
                )
                state.openTrades.forEach { trade ->
                    OpenTradeRow(
                        trade = trade,
                        livePrice = mState.quotesByMarket[TradingMarket.fromSymbol(trade.market)]?.price ?: trade.entryPrice,
                        onClose = { onCloseTrade(trade.id) }
                    )
                }
            }

            Text(
                text = strings.disclaimer,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
    }

    if (showRealModeDialog) {
        AlertDialog(
            onDismissRequest = { showRealModeDialog = false },
            containerColor = ObsidianCard,
            title = { Text("Account Mode & Broker Security", color = GoldBright) },
            text = {
                Text(
                    text = "You are currently in DEMO SIMULATOR mode using virtual funds.\n\n" +
                        "Real Account Trading is strictly DISABLED until:\n" +
                        "1. A supported broker with a documented API (e.g. OANDA v20, Kraken Pro, Coinbase Advanced) is configured on your secure backend server.\n" +
                        "2. You explicitly authorize live execution.\n\n" +
                        "API secrets are never stored inside this Android APK.",
                    color = TextPrimary,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showRealModeDialog = false
                    onOpenBrokerSettings()
                }) {
                    Text("Broker Settings", color = GoldPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRealModeDialog = false }) {
                    Text("Stay in Demo", color = TextSecondary)
                }
            }
        )
    }

    if (showCustomLotDialog) {
        AlertDialog(
            onDismissRequest = { showCustomLotDialog = false },
            containerColor = ObsidianCard,
            title = { Text("Custom Lot Size", color = GoldBright) },
            text = {
                OutlinedTextField(
                    value = customLotInput,
                    onValueChange = { customLotInput = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Lots (0.01 - 50.00)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    customLotInput.toDoubleOrNull()?.let { onSetLotSize(it) }
                    showCustomLotDialog = false
                }) {
                    Text("Apply", color = GoldPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomLotDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun OpenTradeRow(
    trade: TradeEntity,
    livePrice: Double,
    onClose: () -> Unit
) {
    val market = TradingMarket.fromSymbol(trade.market)
    val diff = if (trade.side == TradeSide.BUY.name) livePrice - trade.entryPrice else trade.entryPrice - livePrice
    val floatingPnl = diff * trade.lotSize * market.contractSize
    val pnlColor = if (floatingPnl >= 0) BullishEmerald else BearishCrimson
    val sideColor = if (trade.side == TradeSide.BUY.name) BullishEmerald else BearishCrimson

    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianElevated),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(trade.market, style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
                    Text(trade.side, style = MaterialTheme.typography.labelSmall, color = sideColor, fontWeight = FontWeight.Bold)
                    Text("${trade.lotSize} lot", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                Text(
                    text = "Entry ${"%.2f".format(trade.entryPrice)} → Live ${"%.2f".format(livePrice)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(
                    text = "SL ${"%.2f".format(trade.stopLoss)} • TP ${"%.2f".format(trade.takeProfit)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatSignedUsd(floatingPnl),
                    style = MaterialTheme.typography.titleMedium,
                    color = pnlColor,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close trade", tint = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun ModePill(text: String, color: Color, bg: Color, onClick: () -> Unit) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    )
}

@Composable
private fun MetricTile(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianSurface)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(text = value, style = MaterialTheme.typography.titleMedium, color = valueColor, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

fun formatSignedUsd(amount: Double): String {
    val sign = if (amount >= 0) "+" else "-"
    return "$sign$${"%,.2f".format(kotlin.math.abs(amount))}"
}
