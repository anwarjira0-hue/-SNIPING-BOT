package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.Candle
import com.example.model.IndicatorSnapshot
import com.example.model.ScalpSignal
import com.example.model.SignalAction
import com.example.model.Timeframe
import com.example.model.TradingMarket
import com.example.ui.theme.BearishCrimson
import com.example.ui.theme.BullishEmerald
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.InfoCyan
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletEma50
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

@Composable
fun LiveCandlestickChart(
    market: TradingMarket,
    timeframe: Timeframe,
    candles: List<Candle>,
    signal: ScalpSignal?,
    activeEntryPrice: Double?,
    activeStopLoss: Double?,
    activeTakeProfit: Double?,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    var showEma by remember { mutableStateOf(true) }
    var showLevels by remember { mutableStateOf(true) }
    var showOscillator by remember { mutableStateOf(!compact) }
    var inspectedIndex by remember { mutableStateOf<Int?>(null) }

    val visibleCount = if (compact) 45 else 75
    val offsetStart = (candles.size - visibleCount).coerceAtLeast(0)
    val visibleCandles = candles.drop(offsetStart)
    val indicators = signal?.indicators

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(ObsidianCard)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Chart Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "${market.displayName} • ${timeframe.code}",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                val hovered = inspectedIndex?.let { visibleCandles.getOrNull(it) } ?: visibleCandles.lastOrNull()
                if (hovered != null) {
                    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
                    Text(
                        text = "O:${"%.2f".format(hovered.open)} H:${"%.2f".format(hovered.high)} L:${"%.2f".format(hovered.low)} C:${"%.2f".format(hovered.close)} (${timeFmt.format(Date(hovered.openTimeMs))})",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
            if (!compact) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = showEma,
                        onClick = { showEma = !showEma },
                        label = { Text("EMA", style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GoldContainer,
                            selectedLabelColor = GoldBright
                        )
                    )
                    FilterChip(
                        selected = showLevels,
                        onClick = { showLevels = !showLevels },
                        label = { Text("S/R", style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GoldContainer,
                            selectedLabelColor = GoldBright
                        )
                    )
                    FilterChip(
                        selected = showOscillator,
                        onClick = { showOscillator = !showOscillator },
                        label = { Text("RSI", style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GoldContainer,
                            selectedLabelColor = GoldBright
                        )
                    )
                }
            }
        }

        // Indicator Legend
        if (showEma && indicators != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LegendTag("EMA9 ${"%.2f".format(indicators.latestEma9)}", GoldPrimary)
                LegendTag("EMA21 ${"%.2f".format(indicators.latestEma21)}", InfoCyan)
                LegendTag("EMA50 ${"%.2f".format(indicators.latestEma50)}", VioletEma50)
            }
        }

        if (visibleCandles.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 180.dp else 280.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianSurface),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Waiting for live ${market.symbol} candlesticks...",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            // Price range calculation
            val slLine = activeStopLoss ?: signal?.stopLoss
            val tpLine = activeTakeProfit ?: signal?.takeProfit
            val entryLine = activeEntryPrice ?: signal?.entryPrice

            val allPrices = buildList {
                visibleCandles.forEach { add(it.high); add(it.low) }
                if (showLevels && indicators != null) {
                    add(indicators.supportLevel)
                    add(indicators.resistanceLevel)
                }
                slLine?.let { add(it) }
                tpLine?.let { add(it) }
                entryLine?.let { add(it) }
            }
            val rawMax = allPrices.maxOrNull() ?: 1.0
            val rawMin = allPrices.minOrNull() ?: 0.0
            val pad = ((rawMax - rawMin) * 0.08).coerceAtLeast(rawMax * 0.0005)
            val maxP = rawMax + pad
            val minP = rawMin - pad
            val rangeP = (maxP - minP).coerceAtLeast(1e-6)

            val ema9Slice = indicators?.ema9?.drop(offsetStart).orEmpty()
            val ema21Slice = indicators?.ema21?.drop(offsetStart).orEmpty()
            val ema50Slice = indicators?.ema50?.drop(offsetStart).orEmpty()

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 190.dp else 285.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianSurface)
                    .pointerInput(visibleCandles.size) {
                        detectTapGestures { offset ->
                            val idx = ((offset.x / size.width) * visibleCandles.size)
                                .toInt()
                                .coerceIn(0, visibleCandles.lastIndex)
                            inspectedIndex = if (inspectedIndex == idx) null else idx
                        }
                    }
                    .pointerInput(visibleCandles.size) {
                        detectDragGestures(
                            onDragEnd = { inspectedIndex = null },
                            onDragCancel = { inspectedIndex = null }
                        ) { change, _ ->
                            val idx = ((change.position.x / size.width) * visibleCandles.size)
                                .toInt()
                                .coerceIn(0, visibleCandles.lastIndex)
                            inspectedIndex = idx
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(vertical = 8.dp, horizontal = 6.dp)) {
                    val w = size.width
                    val h = size.height
                    fun priceToY(p: Double): Float =
                        (h - ((p - minP) / rangeP) * h).toFloat().coerceIn(0f, h)

                    // Subtle grid lines
                    val gridSteps = 4
                    for (g in 1 until gridSteps) {
                        val y = h * (g.toFloat() / gridSteps)
                        drawLine(
                            color = ObsidianBorder.copy(alpha = 0.45f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1f
                        )
                    }

                    // Support & Resistance
                    if (showLevels && indicators != null) {
                        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        drawLine(
                            color = BullishEmerald.copy(alpha = 0.45f),
                            start = Offset(0f, priceToY(indicators.supportLevel)),
                            end = Offset(w, priceToY(indicators.supportLevel)),
                            strokeWidth = 1.5f,
                            pathEffect = dash
                        )
                        drawLine(
                            color = BearishCrimson.copy(alpha = 0.45f),
                            start = Offset(0f, priceToY(indicators.resistanceLevel)),
                            end = Offset(w, priceToY(indicators.resistanceLevel)),
                            strokeWidth = 1.5f,
                            pathEffect = dash
                        )
                    }

                    // Candles
                    val stepX = w / visibleCandles.size.coerceAtLeast(1)
                    val bodyWidth = (stepX * 0.62f).coerceIn(3f, 18f)

                    visibleCandles.forEachIndexed { idx, c ->
                        val cx = idx * stepX + stepX * 0.5f
                        val yHigh = priceToY(c.high)
                        val yLow = priceToY(c.low)
                        val yOpen = priceToY(c.open)
                        val yClose = priceToY(c.close)
                        val color = if (c.isBullish) BullishEmerald else BearishCrimson

                        drawLine(
                            color = color,
                            start = Offset(cx, yHigh),
                            end = Offset(cx, yLow),
                            strokeWidth = max(1.5f, bodyWidth * 0.16f)
                        )
                        val top = min(yOpen, yClose)
                        val bodyH = max(2f, abs(yClose - yOpen))
                        drawRect(
                            color = color,
                            topLeft = Offset(cx - bodyWidth / 2f, top),
                            size = Size(bodyWidth, bodyH)
                        )
                    }

                    // EMAs
                    if (showEma) {
                        drawEmaLine(ema9Slice, stepX, GoldPrimary, ::priceToY)
                        drawEmaLine(ema21Slice, stepX, InfoCyan, ::priceToY)
                        drawEmaLine(ema50Slice, stepX, VioletEma50, ::priceToY)
                    }

                    // Entry, Stop Loss, Take Profit lines
                    val tradeDash = PathEffect.dashPathEffect(floatArrayOf(12f, 6f), 0f)
                    entryLine?.let {
                        val y = priceToY(it)
                        drawLine(GoldBright, Offset(0f, y), Offset(w, y), strokeWidth = 2f)
                    }
                    slLine?.let {
                        val y = priceToY(it)
                        drawLine(BearishCrimson, Offset(0f, y), Offset(w, y), strokeWidth = 2.2f, pathEffect = tradeDash)
                    }
                    tpLine?.let {
                        val y = priceToY(it)
                        drawLine(BullishEmerald, Offset(0f, y), Offset(w, y), strokeWidth = 2.2f, pathEffect = tradeDash)
                    }

                    // Buy / Sell Signal Marker on latest candle
                    if (signal != null && signal.action != SignalAction.HOLD && visibleCandles.isNotEmpty()) {
                        val lastIdx = visibleCandles.lastIndex
                        val cx = lastIdx * stepX + stepX * 0.5f
                        val lastC = visibleCandles.last()
                        if (signal.action == SignalAction.BUY) {
                            val y = (priceToY(lastC.low) + 12f).coerceAtMost(h - 4f)
                            val marker = Path().apply {
                                moveTo(cx, y - 10f)
                                lineTo(cx - 7f, y)
                                lineTo(cx + 7f, y)
                                close()
                            }
                            drawPath(marker, BullishEmerald)
                        } else {
                            val y = (priceToY(lastC.high) - 12f).coerceAtLeast(4f)
                            val marker = Path().apply {
                                moveTo(cx, y + 10f)
                                lineTo(cx - 7f, y)
                                lineTo(cx + 7f, y)
                                close()
                            }
                            drawPath(marker, BearishCrimson)
                        }
                    }

                    // Interactive Crosshair
                    inspectedIndex?.let { idx ->
                        val cx = idx * stepX + stepX * 0.5f
                        val c = visibleCandles[idx]
                        val cy = priceToY(c.close)
                        drawLine(GoldBright.copy(alpha = 0.6f), Offset(cx, 0f), Offset(cx, h), strokeWidth = 1.2f)
                        drawLine(GoldBright.copy(alpha = 0.6f), Offset(0f, cy), Offset(w, cy), strokeWidth = 1.2f)
                        drawCircle(GoldBright, radius = 4.5f, center = Offset(cx, cy))
                    }
                }

                // Right-side level badges
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    tpLine?.let { PriceTag("TP ${"%.2f".format(it)}", BullishEmerald) }
                    entryLine?.let { PriceTag("ENT ${"%.2f".format(it)}", GoldBright) }
                    slLine?.let { PriceTag("SL ${"%.2f".format(it)}", BearishCrimson) }
                }
            }

            // Oscillator Sub-Chart (RSI 14 + MACD Hist)
            if (showOscillator && indicators != null) {
                val rsiSlice = indicators.rsiSeries.drop(offsetStart)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "RSI(14): ${"%.1f".format(indicators.rsi14)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldPrimary
                    )
                    Text(
                        text = "MACD Hist: ${"%.3f".format(indicators.macdHistogram)} • ATR: ${"%.2f".format(indicators.atr14)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ObsidianSurface)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        // 70 and 30 RSI bands
                        drawLine(BearishCrimson.copy(alpha = 0.35f), Offset(0f, h * 0.3f), Offset(w, h * 0.3f), 1f, pathEffect = dash)
                        drawLine(BullishEmerald.copy(alpha = 0.35f), Offset(0f, h * 0.7f), Offset(w, h * 0.7f), 1f, pathEffect = dash)

                        val stepX = w / rsiSlice.size.coerceAtLeast(1)
                        val path = Path()
                        var started = false
                        rsiSlice.forEachIndexed { idx, value ->
                            if (value != null) {
                                val x = idx * stepX + stepX * 0.5f
                                val y = (h - (value.coerceIn(0.0, 100.0) / 100.0) * h).toFloat()
                                if (!started) {
                                    path.moveTo(x, y)
                                    started = true
                                } else {
                                    path.lineTo(x, y)
                                }
                            }
                        }
                        if (started) {
                            drawPath(path, color = GoldPrimary, style = Stroke(width = 2.2f))
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawEmaLine(
    series: List<Double?>,
    stepX: Float,
    color: Color,
    priceToY: (Double) -> Float
) {
    val path = Path()
    var started = false
    series.forEachIndexed { idx, value ->
        if (value != null) {
            val x = idx * stepX + stepX * 0.5f
            val y = priceToY(value)
            if (!started) {
                path.moveTo(x, y)
                started = true
            } else {
                path.lineTo(x, y)
            }
        }
    }
    if (started) {
        drawPath(path, color = color, style = Stroke(width = 2.0f))
    }
}

@Composable
private fun LegendTag(text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(2.dp))
                .background(color)
                .height(3.dp)
                .padding(horizontal = 5.dp)
        )
        Text(text = text, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}

@Composable
private fun PriceTag(text: String, color: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(ObsidianBlackOpacity)
            .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

private val ObsidianBlackOpacity = Color(0xCC07080B)
