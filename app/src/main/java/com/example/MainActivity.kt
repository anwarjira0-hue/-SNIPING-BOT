package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.model.TradeSide
import com.example.ui.localization.AppStrings
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChartScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SignalsScreen
import com.example.ui.theme.AiScalpingBotTheme
import com.example.ui.theme.BearishContainer
import com.example.ui.theme.BearishCrimson
import com.example.ui.theme.BullishContainer
import com.example.ui.theme.BullishEmerald
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.TradingViewModel
import kotlinx.coroutines.delay

private const val ROUTE_DASHBOARD = "dashboard"
private const val ROUTE_CHART = "chart"
private const val ROUTE_SIGNALS = "signals"
private const val ROUTE_HISTORY = "history"
private const val ROUTE_SETTINGS = "settings"

private data class NavDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            val context = LocalContext.current
            val vm: TradingViewModel = viewModel(factory = TradingViewModel.Factory(context))
            val activeEmail by vm.activeEmailFlow.collectAsStateWithLifecycle()
            val authState by vm.authState.collectAsStateWithLifecycle()
            val uiState by vm.uiState.collectAsStateWithLifecycle()

            AiScalpingBotTheme(highContrastDark = uiState.appSettings.highContrastDark) {
                if (activeEmail.isNullOrBlank()) {
                    AuthScreen(
                        authState = authState,
                        onLogin = vm::login,
                        onRegister = vm::register,
                        onLookupQuestion = vm::lookupRecoveryQuestion,
                        onResetPassword = vm::resetPassword,
                        onClearMessages = vm::clearAuthMessages
                    )
                } else {
                    TradingTerminalShell(vm = vm, uiState = uiState)
                }
            }
        }
    }
}

@Composable
private fun TradingTerminalShell(
    vm: TradingViewModel,
    uiState: com.example.ui.viewmodel.TradingUiState
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DASHBOARD
    val strings = AppStrings.forLanguage(uiState.language)

    val destinations = listOf(
        NavDestination(ROUTE_DASHBOARD, strings.navDashboard, Icons.Default.Dashboard),
        NavDestination(ROUTE_CHART, strings.navChart, Icons.Default.CandlestickChart),
        NavDestination(ROUTE_SIGNALS, strings.navSignals, Icons.Default.AutoAwesome),
        NavDestination(ROUTE_HISTORY, strings.navHistory, Icons.Default.History),
        NavDestination(ROUTE_SETTINGS, strings.navSettings, Icons.Default.Settings)
    )

    // Auto-dismiss transient feedback banner
    LaunchedEffect(uiState.bannerMessage) {
        if (uiState.bannerMessage != null) {
            delay(4000L)
            vm.dismissBanner()
        }
    }

    Scaffold(
        containerColor = ObsidianBlack,
        contentWindowInsets = WindowInsets.navigationBars,
        bottomBar = {
            NavigationBar(
                containerColor = ObsidianSurface,
                contentColor = GoldPrimary,
                windowInsets = WindowInsets.navigationBars
            ) {
                destinations.forEach { dest ->
                    val selected = currentRoute == dest.route
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(dest.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(dest.icon, contentDescription = dest.label) },
                        label = { Text(dest.label, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = GoldBright,
                            selectedTextColor = GoldBright,
                            indicatorColor = GoldContainer,
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary
                        ),
                        modifier = Modifier.testTag("nav_${dest.route}")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = ROUTE_DASHBOARD,
                modifier = Modifier.fillMaxSize()
            ) {
                composable(ROUTE_DASHBOARD) {
                    DashboardScreen(
                        state = uiState,
                        strings = strings,
                        onSelectMarket = vm::selectMarket,
                        onSelectTimeframe = vm::selectTimeframe,
                        onSetLotSize = vm::setLotSize,
                        onToggleAutoTrading = vm::toggleAutoTrading,
                        onManualBuy = { sl, tp -> vm.executeManualOrder(TradeSide.BUY, sl, tp) },
                        onManualSell = { sl, tp -> vm.executeManualOrder(TradeSide.SELL, sl, tp) },
                        onCloseTrade = vm::closeTrade,
                        onCloseAllTrades = vm::closeAllTrades,
                        onEmergencyStop = vm::emergencyStop,
                        onClearEmergencyLock = vm::clearEmergencyLock,
                        onRefreshMarket = vm::refreshNow,
                        onOpenChartTab = { navController.navigate(ROUTE_CHART) },
                        onOpenBrokerSettings = { navController.navigate(ROUTE_SETTINGS) }
                    )
                }
                composable(ROUTE_CHART) {
                    ChartScreen(
                        state = uiState,
                        onSelectMarket = vm::selectMarket,
                        onSelectTimeframe = vm::selectTimeframe
                    )
                }
                composable(ROUTE_SIGNALS) {
                    SignalsScreen(
                        state = uiState,
                        strings = strings,
                        onExecuteSignal = { side, sl, tp ->
                            vm.executeManualOrder(side, sl, tp)
                        }
                    )
                }
                composable(ROUTE_HISTORY) {
                    HistoryScreen(
                        state = uiState,
                        onCloseTrade = vm::closeTrade
                    )
                }
                composable(ROUTE_SETTINGS) {
                    SettingsScreen(
                        state = uiState,
                        strings = strings,
                        onSaveRiskSettings = vm::saveRiskSettings,
                        onUpdateAppSettings = vm::updateAppSettings,
                        onResetDemoCapital = vm::resetDemoCapital,
                        onClearEmergencyLock = vm::clearEmergencyLock,
                        onLogout = vm::logout
                    )
                }
            }

            // Floating Top Feedback Toast
            AnimatedVisibility(
                visible = uiState.bannerMessage != null,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                val isErr = uiState.bannerIsError
                val bg = if (isErr) BearishContainer else BullishContainer
                val border = if (isErr) BearishCrimson else BullishEmerald
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(bg)
                        .border(1.dp, border, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = uiState.bannerMessage.orEmpty(),
                        color = TextPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = vm::dismissBanner) {
                        Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = TextPrimary)
                    }
                }
            }
        }
    }
}
