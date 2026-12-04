package com.example

import com.example.data.local.PasswordHasher
import com.example.domain.LocalSampleAiScalpingAdvisor
import com.example.domain.ScalpingEngine
import com.example.model.Candle
import com.example.model.Timeframe
import com.example.model.TradingMarket
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScalpingAndRiskTest {

    @Test
    fun passwordHasher_verifiesCorrectAndRejectsWrongPassword() {
        val salt = PasswordHasher.generateSaltBase64()
        val hash = PasswordHasher.hashSecret("GoldScalper2026!", salt)
        assertTrue(PasswordHasher.verifySecret("GoldScalper2026!", salt, hash))
        assertFalse(PasswordHasher.verifySecret("WrongPassword", salt, hash))
    }

    @Test
    fun scalpingEngine_computesValidIndicatorsAndStops() = runTest {
        val candles = (0 until 80).map { idx ->
            val base = 2650.0 + idx * 0.65
            Candle(
                openTimeMs = 1_700_000_000_000L + idx * 300_000L,
                open = base - 0.3,
                high = base + 1.2,
                low = base - 0.8,
                close = base + 0.4,
                volume = 120.0 + idx
            )
        }
        val signal = ScalpingEngine.evaluateSignal(
            market = TradingMarket.XAUUSD,
            timeframe = Timeframe.M5,
            candles = candles,
            livePrice = candles.last().close,
            advisor = LocalSampleAiScalpingAdvisor()
        )
        assertTrue(signal.indicators.latestEma9 > signal.indicators.latestEma21)
        assertTrue(signal.indicators.latestEma21 > signal.indicators.latestEma50)
        assertTrue(signal.indicators.rsi14 in 0.0..100.0)
        assertTrue(signal.indicators.atr14 > 0.0)
        assertTrue(signal.stopLoss > 0.0)
        assertTrue(signal.takeProfit > 0.0)
        assertEquals(2.0, signal.riskRewardRatio, 0.01)
    }
}
