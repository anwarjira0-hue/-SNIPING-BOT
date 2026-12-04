package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.SignalAction
import com.example.model.Timeframe
import com.example.model.TradingMarket
import com.example.ui.components.LiveCandlestickChart
import com.example.ui.theme.BearishCrimson
import com.example.ui.theme.BullishEmerald
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldOnPrimary
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.TradingUiState

@Composable
fun ChartScreen(
    state: TradingUiState,
    onSelectMarket: (TradingMarket) -> Unit,
    onSelectTimeframe: (Timeframe) -> Unit
) {
    val activeMarket = state.selectedMarket
    val signal = state.marketState.scalpSignal
    val activeTrade = state.openTrades.firstOrNull { it.market == activeMarket.symbol }
    val quote = state.marketState.activeQuote

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${activeMarket.displayName} Live Chart",
                        style = MaterialTheme.typography.headlineSmall,
                        color = GoldBright,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = quote?.let { "$${"%,.2f".format(it.price)} • ${it.sourceName}" } ?: "Connecting...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TradingMarket.entries.forEach { m ->
                        FilterChip(
                            selected = activeMarket == m,
                            onClick = { onSelectMarket(m) },
                            label = { Text(m.symbol) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GoldContainer,
                                selectedLabelColor = GoldBright
                            )
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Timeframe.entries.forEach { tf ->
                    FilterChip(
                        selected = state.selectedTimeframe == tf,
                        onClick = { onSelectTimeframe(tf) },
                        label = { Text(tf.code, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GoldPrimary,
                            selectedLabelColor = GoldOnPrimary
                        )
                    )
                }
            }

            LiveCandlestickChart(
                market = activeMarket,
                timeframe = state.selectedTimeframe,
                candles = state.marketState.candles,
                signal = signal,
                activeEntryPrice = activeTrade?.entryPrice,
                activeStopLoss = activeTrade?.stopLoss,
                activeTakeProfit = activeTrade?.takeProfit,
                compact = false
            )

            if (signal != null) {
                val ind = signal.indicators
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, ObsidianBorder, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val actionColor = when (signal.action) {
                            SignalAction.BUY -> BullishEmerald
                            SignalAction.SELL -> BearishCrimson
                            SignalAction.HOLD -> GoldPrimary
                        }
                        Text(
                            text = "Chart Overlay Summary • Signal: ${signal.action.name}",
                            style = MaterialTheme.typography.titleMedium,
                            color = actionColor
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Support: ${"%.2f".format(ind.supportLevel)}", style = MaterialTheme.typography.labelMedium, color = BullishEmerald)
                            Text("Resistance: ${"%.2f".format(ind.resistanceLevel)}", style = MaterialTheme.typography.labelMedium, color = BearishCrimson)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Pattern: ${ind.candlePattern}", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Text("ATR: ${"%.2f".format(ind.atr14)} (${ind.volatilityRegime.name})", style = MaterialTheme.typography.labelMedium, color = GoldPrimary)
                        }
                    }
                }
            }
        }
    }
}
