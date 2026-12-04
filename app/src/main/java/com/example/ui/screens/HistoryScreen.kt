package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.TradeEntity
import com.example.model.CloseReason
import com.example.model.TradeSide
import com.example.model.TradeStatus
import com.example.model.TradingMarket
import com.example.ui.theme.BearishCrimson
import com.example.ui.theme.BullishEmerald
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.TradingUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class HistoryTab(val label: String) {
    OPEN("Open"),
    CLOSED("Closed"),
    STATS("Stats")
}

@Composable
fun HistoryScreen(
    state: TradingUiState,
    onCloseTrade: (Long) -> Unit
) {
    var selectedTab by remember { mutableStateOf(HistoryTab.OPEN) }
    val dateFmt = remember { SimpleDateFormat("MMM dd, HH:mm:ss", Locale.getDefault()) }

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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Demo Trade History & Statistics",
                style = MaterialTheme.typography.headlineSmall,
                color = GoldBright,
                fontWeight = FontWeight.Bold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HistoryTab.entries.forEach { tab ->
                    val countSuffix = when (tab) {
                        HistoryTab.OPEN -> " (${state.openTrades.size})"
                        HistoryTab.CLOSED -> " (${state.closedTrades.size})"
                        HistoryTab.STATS -> ""
                    }
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        label = { Text("${tab.label}$countSuffix") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GoldContainer,
                            selectedLabelColor = GoldBright
                        )
                    )
                }
            }

            when (selectedTab) {
                HistoryTab.OPEN -> {
                    if (state.openTrades.isEmpty()) {
                        EmptyHistoryCard("No open demo positions. Execute a BUY or SELL order from the Desk or AI Signal screen.")
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(state.openTrades, key = { it.id }) { trade ->
                                val live = state.marketState.quotesByMarket[TradingMarket.fromSymbol(trade.market)]?.price ?: trade.entryPrice
                                TradeHistoryCard(
                                    trade = trade,
                                    livePrice = live,
                                    dateText = dateFmt.format(Date(trade.openedAtMs)),
                                    onClose = { onCloseTrade(trade.id) }
                                )
                            }
                        }
                    }
                }

                HistoryTab.CLOSED -> {
                    if (state.closedTrades.isEmpty()) {
                        EmptyHistoryCard("No closed trades yet. Closed demo trades and SL/TP executions will appear here.")
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(state.closedTrades, key = { it.id }) { trade ->
                                TradeHistoryCard(
                                    trade = trade,
                                    livePrice = trade.exitPrice ?: trade.entryPrice,
                                    dateText = dateFmt.format(Date(trade.closedAtMs ?: trade.openedAtMs)),
                                    onClose = null
                                )
                            }
                        }
                    }
                }

                HistoryTab.STATS -> {
                    val s = state.stats
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatCard("Total Closed", "${s.totalClosed}", TextPrimary, Modifier.weight(1f))
                            StatCard("Win Rate", "${"%.1f".format(s.winRatePercent)}%", GoldBright, Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatCard("Wins / Losses", "${s.wins}W / ${s.losses}L", TextPrimary, Modifier.weight(1f))
                            StatCard("Profit Factor", "${"%.2f".format(s.profitFactor)}", GoldPrimary, Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatCard(
                                "Net Demo P/L",
                                formatSignedUsd(s.netProfitUsd),
                                if (s.netProfitUsd >= 0) BullishEmerald else BearishCrimson,
                                Modifier.weight(1f)
                            )
                            StatCard("Best Trade", formatSignedUsd(s.bestTradeUsd), BullishEmerald, Modifier.weight(1f))
                        }
                        StatCard("Worst Trade", formatSignedUsd(s.worstTradeUsd), BearishCrimson, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
private fun TradeHistoryCard(
    trade: TradeEntity,
    livePrice: Double,
    dateText: String,
    onClose: (() -> Unit)?
) {
    val market = TradingMarket.fromSymbol(trade.market)
    val isOpen = trade.status == TradeStatus.OPEN.name
    val pnl = if (isOpen) {
        val diff = if (trade.side == TradeSide.BUY.name) livePrice - trade.entryPrice else trade.entryPrice - livePrice
        diff * trade.lotSize * market.contractSize
    } else trade.pnlUsd

    val pnlColor = if (pnl >= 0) BullishEmerald else BearishCrimson
    val sideColor = if (trade.side == TradeSide.BUY.name) BullishEmerald else BearishCrimson

    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, ObsidianBorder, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(trade.market, style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
                    Text(trade.side, style = MaterialTheme.typography.labelLarge, color = sideColor, fontWeight = FontWeight.Bold)
                    Text("${trade.lotSize} lot • ${trade.timeframe}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                Text(formatSignedUsd(pnl), style = MaterialTheme.typography.titleMedium, color = pnlColor, fontWeight = FontWeight.Bold)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = "Entry: ${"%.2f".format(trade.entryPrice)}  |  ${if (isOpen) "Live" else "Exit"}: ${"%.2f".format(livePrice)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(
                    text = CloseReason.fromName(trade.closeReason).label,
                    style = MaterialTheme.typography.labelSmall,
                    color = GoldPrimary
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "SL ${"%.2f".format(trade.stopLoss)} • TP ${"%.2f".format(trade.takeProfit)} • $dateText",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                if (onClose != null) {
                    Button(
                        onClick = onClose,
                        colors = ButtonDefaults.buttonColors(containerColor = GoldContainer, contentColor = GoldBright),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Close", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianCard)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.headlineSmall, color = color, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun EmptyHistoryCard(message: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, ObsidianBorder, RoundedCornerShape(16.dp))
    ) {
        Text(
            text = message,
            color = TextSecondary,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(20.dp)
        )
    }
}
