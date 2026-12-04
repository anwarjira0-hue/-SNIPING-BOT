package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettingsEntity
import com.example.data.local.RiskSettingsEntity
import com.example.model.AppLanguage
import com.example.model.TradingSessionFilter
import com.example.ui.localization.UiStrings
import com.example.ui.theme.BearishContainer
import com.example.ui.theme.BearishCrimson
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldOnPrimary
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.TradingUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: TradingUiState,
    strings: UiStrings,
    onSaveRiskSettings: (RiskSettingsEntity) -> Unit,
    onUpdateAppSettings: (AppSettingsEntity) -> Unit,
    onResetDemoCapital: (Double) -> Unit,
    onClearEmergencyLock: () -> Unit,
    onLogout: () -> Unit
) {
    val risk = state.riskSettings
    val app = state.appSettings

    var maxDailyLoss by remember(risk) { mutableStateOf(risk.maxDailyLossUsd.toInt().toString()) }
    var maxDrawdown by remember(risk) { mutableStateOf(risk.maxDrawdownPercent.toString()) }
    var riskPct by remember(risk) { mutableStateOf(risk.riskPercentPerTrade.toString()) }
    var maxTrades by remember(risk) { mutableStateOf(risk.maxOpenTrades.toString()) }
    var dailyTarget by remember(risk) { mutableStateOf(risk.dailyProfitTargetUsd.toInt().toString()) }
    var selectedSession by remember(risk) { mutableStateOf(TradingSessionFilter.fromName(risk.sessionFilter)) }
    var emergencyProtection by remember(risk) { mutableStateOf(risk.emergencyProtectionEnabled) }

    var demoCapitalResetText by remember { mutableStateOf("10000") }
    var backendUrlText by remember(app) { mutableStateOf(app.brokerBackendUrl) }
    var brokerAuthorized by remember(app) { mutableStateOf(app.brokerAuthorized) }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Settings, Risk & Broker Architecture",
                style = MaterialTheme.typography.headlineSmall,
                color = GoldBright,
                fontWeight = FontWeight.Bold
            )

            // 1. User Profile & Logout
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AccountCircle, contentDescription = null, tint = GoldPrimary)
                            Column {
                                Text(state.user?.fullName ?: "Trader", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(state.user?.email ?: "", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }
                        }
                        OutlinedButton(
                            onClick = onLogout,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("logout_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Logout", tint = BearishCrimson)
                            Text(" Logout", color = BearishCrimson)
                        }
                    }

                    Text("Reset / Fund Virtual Demo Balance (Simulated)", style = MaterialTheme.typography.labelLarge, color = GoldPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = demoCapitalResetText,
                            onValueChange = { demoCapitalResetText = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("Virtual USD") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { demoCapitalResetText.toDoubleOrNull()?.let(onResetDemoCapital) },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = GoldOnPrimary),
                            modifier = Modifier.height(52.dp)
                        ) {
                            Text("Reset Demo", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 2. Language, Dark Theme, Sound & Trading Preferences
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("App & Trading Preferences", style = MaterialTheme.typography.titleMedium, color = GoldBright)

                    Text("Language", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = app.languageCode == lang.code,
                                onClick = { onUpdateAppSettings(app.copy(languageCode = lang.code)) },
                                label = { Text(lang.displayName) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GoldContainer,
                                    selectedLabelColor = GoldBright
                                )
                            )
                        }
                    }

                    SettingSwitchRow(
                        title = "High-Contrast Obsidian Dark Theme",
                        checked = app.highContrastDark,
                        onCheckedChange = { onUpdateAppSettings(app.copy(highContrastDark = it)) }
                    )
                    SettingSwitchRow(
                        title = "Sound Notifications (Order / SL / TP)",
                        checked = app.soundNotificationsEnabled,
                        onCheckedChange = { onUpdateAppSettings(app.copy(soundNotificationsEnabled = it)) }
                    )

                    Text(
                        text = "Auto-Trade Minimum Confidence: ${app.minAutoConfidence}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary
                    )
                    Slider(
                        value = app.minAutoConfidence.toFloat(),
                        onValueChange = {
                            onUpdateAppSettings(app.copy(minAutoConfidence = it.roundToInt()))
                        },
                        valueRange = 50f..90f,
                        colors = SliderDefaults.colors(thumbColor = GoldPrimary, activeTrackColor = GoldPrimary)
                    )
                }
            }

            // 3. Risk Management System
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = GoldPrimary)
                        Text("Risk Management Rules", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                    }
                    Text(
                        text = "Invariant: Trades without a valid Stop Loss are always blocked.",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarningAmber
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = maxDailyLoss,
                            onValueChange = { maxDailyLoss = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("Max Daily Loss ($)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxDrawdown,
                            onValueChange = { maxDrawdown = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("Max Drawdown (%)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = riskPct,
                            onValueChange = { riskPct = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("Risk / Trade (%)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxTrades,
                            onValueChange = { maxTrades = it.filter { c -> c.isDigit() } },
                            label = { Text("Max Open Trades") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = dailyTarget,
                        onValueChange = { dailyTarget = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Daily Profit Target ($)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Trading Session Filter", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TradingSessionFilter.entries.forEach { sf ->
                            FilterChip(
                                selected = selectedSession == sf,
                                onClick = { selectedSession = sf },
                                label = { Text(sf.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GoldContainer,
                                    selectedLabelColor = GoldBright
                                )
                            )
                        }
                    }

                    SettingSwitchRow(
                        title = "Emergency Account Protection",
                        checked = emergencyProtection,
                        onCheckedChange = { emergencyProtection = it }
                    )

                    if (state.account?.emergencyLocked == true) {
                        Button(
                            onClick = onClearEmergencyLock,
                            colors = ButtonDefaults.buttonColors(containerColor = BearishContainer, contentColor = BearishCrimson),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Reset Active Emergency Lock")
                        }
                    }

                    Button(
                        onClick = {
                            onSaveRiskSettings(
                                risk.copy(
                                    maxDailyLossUsd = maxDailyLoss.toDoubleOrNull() ?: risk.maxDailyLossUsd,
                                    maxDrawdownPercent = maxDrawdown.toDoubleOrNull() ?: risk.maxDrawdownPercent,
                                    riskPercentPerTrade = riskPct.toDoubleOrNull() ?: risk.riskPercentPerTrade,
                                    maxOpenTrades = maxTrades.toIntOrNull() ?: risk.maxOpenTrades,
                                    dailyProfitTargetUsd = dailyTarget.toDoubleOrNull() ?: risk.dailyProfitTargetUsd,
                                    sessionFilter = selectedSession.name,
                                    emergencyProtectionEnabled = emergencyProtection
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = GoldOnPrimary),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_risk_button")
                    ) {
                        Text("Save Risk Rules", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 4. Secure Broker Connection Architecture
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, WarningAmber.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = WarningAmber)
                        Text("Broker Connection (Secure Backend)", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                    }
                    Text(
                        text = strings.brokerNotice,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "• Supported documented APIs: OANDA v20 (XAUUSD), Kraken Pro / Coinbase Advanced (BTCUSD).\n" +
                            "• Zero-Secret APK Rule: Broker API keys & secrets live exclusively on your HTTPS backend server, never inside the Android client.\n" +
                            "• Live Real Trading Status: DISABLED (Demo Simulator Active).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = backendUrlText,
                        onValueChange = { backendUrlText = it },
                        label = { Text("Secure Backend Gateway URL (HTTPS)") },
                        placeholder = { Text("https://api.your-trading-backend.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    SettingSwitchRow(
                        title = "Explicit Live Execution Authorization (Requires Verified Backend)",
                        checked = brokerAuthorized,
                        onCheckedChange = { brokerAuthorized = it }
                    )
                    OutlinedButton(
                        onClick = {
                            onUpdateAppSettings(
                                app.copy(
                                    brokerBackendUrl = backendUrlText.trim(),
                                    brokerAuthorized = brokerAuthorized && backendUrlText.trim().startsWith("https://")
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Broker Endpoint Config (Real Mode Remains Disabled)", color = GoldPrimary)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SettingSwitchRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = GoldOnPrimary, checkedTrackColor = GoldPrimary)
        )
    }
}
