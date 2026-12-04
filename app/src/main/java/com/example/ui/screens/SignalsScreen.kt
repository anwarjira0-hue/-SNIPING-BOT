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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.SignalAction
import com.example.model.TradeSide
import com.example.ui.localization.UiStrings
import com.example.ui.theme.BearishContainer
import com.example.ui.theme.BearishCrimson
import com.example.ui.theme.BullishContainer
import com.example.ui.theme.BullishEmerald
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldOnPrimary
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.InfoCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletEma50
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.TradingUiState

@Composable
fun SignalsScreen(
    state: TradingUiState,
    strings: UiStrings,
    onExecuteSignal: (TradeSide, Double, Double) -> Unit
) {
    val signal = state.marketState.scalpSignal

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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "AI Scalping Signal Engine",
                style = MaterialTheme.typography.headlineSmall,
                color = GoldBright,
                fontWeight = FontWeight.Bold
            )

            // Firebase AI notice per declined-Firebase requirement
            Card(
                colors = CardDefaults.cardColors(containerColor = GoldContainer.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, GoldPrimary.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = GoldBright, modifier = Modifier.size(18.dp))
                    Text(
                        text = strings.aiFirebaseNotice,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                }
            }

            if (signal == null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Loading live candlesticks to compute technical indicators...",
                        color = TextSecondary,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            } else {
                val actionColor = when (signal.action) {
                    SignalAction.BUY -> BullishEmerald
                    SignalAction.SELL -> BearishCrimson
                    SignalAction.HOLD -> WarningAmber
                }
                val actionBg = when (signal.action) {
                    SignalAction.BUY -> BullishContainer
                    SignalAction.SELL -> BearishContainer
                    SignalAction.HOLD -> GoldContainer
                }

                // Signal Summary Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, actionColor.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "${signal.market.symbol} • ${signal.timeframe.code}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextSecondary
                                )
                                Text(
                                    text = "${signal.action.name} SIGNAL",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = actionColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(actionBg)
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "${signal.confidenceScore}%",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = actionColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "${strings.confidence}: ${signal.confidenceScore}/100 • ${strings.riskReward} 1:${"%.1f".format(signal.riskRewardRatio)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                            LinearProgressIndicator(
                                progress = { signal.confidenceScore / 100f },
                                color = actionColor,
                                trackColor = ObsidianSurface,
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))
                            )
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SignalPriceBox(strings.entryPrice, signal.entryPrice, GoldBright, Modifier.weight(1f))
                            SignalPriceBox(strings.stopLoss, signal.stopLoss, BearishCrimson, Modifier.weight(1f))
                            SignalPriceBox(strings.takeProfit, signal.takeProfit, BullishEmerald, Modifier.weight(1f))
                        }

                        if (signal.action != SignalAction.HOLD) {
                            val side = if (signal.action == SignalAction.BUY) TradeSide.BUY else TradeSide.SELL
                            Button(
                                onClick = { onExecuteSignal(side, signal.stopLoss, signal.takeProfit) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = actionColor,
                                    contentColor = if (side == TradeSide.BUY) ObsidianBlack else TextPrimary
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("execute_signal_button")
                            ) {
                                Text("Execute ${side.name} (${state.selectedLotSize} lot) in Demo", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Technical Indicators Grid
                val ind = signal.indicators
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Live Quantitative Indicators", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                        Text(ind.trendSummary, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IndChip("EMA 9", "%.2f".format(ind.latestEma9), GoldPrimary, Modifier.weight(1f))
                            IndChip("EMA 21", "%.2f".format(ind.latestEma21), InfoCyan, Modifier.weight(1f))
                            IndChip("EMA 50", "%.2f".format(ind.latestEma50), VioletEma50, Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IndChip("RSI (14)", "%.1f".format(ind.rsi14), GoldBright, Modifier.weight(1f))
                            IndChip("MACD", "%.3f".format(ind.macdLine), TextPrimary, Modifier.weight(1f))
                            IndChip("ATR Filter", ind.volatilityRegime.name, WarningAmber, Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IndChip("Support", "%.2f".format(ind.supportLevel), BullishEmerald, Modifier.weight(1f))
                            IndChip("Resistance", "%.2f".format(ind.resistanceLevel), BearishCrimson, Modifier.weight(1f))
                        }
                        IndChip("Candlestick Pattern", ind.candlePattern, GoldPrimary, Modifier.fillMaxWidth())
                    }
                }

                // Rationale + Sample AI Note
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(18.dp))
                            Text("Signal Breakdown & AI Commentary", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                        }
                        signal.rationaleBullets.forEach { bullet ->
                            Text("• $bullet", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = signal.aiNarrative,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }

                Text(
                    text = strings.disclaimer,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun SignalPriceBox(label: String, price: Double, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianSurface)
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text("%.2f".format(price), style = MaterialTheme.typography.labelLarge, color = color, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun IndChip(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianSurface)
            .padding(10.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.labelLarge, color = color, fontWeight = FontWeight.Bold)
    }
}
