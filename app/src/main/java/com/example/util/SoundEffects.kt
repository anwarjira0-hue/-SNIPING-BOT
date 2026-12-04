package com.example.util

import android.media.AudioManager
import android.media.ToneGenerator

object SoundEffects {
    fun playOrderExecuted() {
        playTone(ToneGenerator.TONE_PROP_ACK, 120)
    }

    fun playTakeProfit() {
        playTone(ToneGenerator.TONE_PROP_BEEP2, 180)
    }

    fun playStopLossOrAlert() {
        playTone(ToneGenerator.TONE_SUP_PIP, 220)
    }

    private fun playTone(toneType: Int, durationMs: Int) {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 55)
            tg.startTone(toneType, durationMs)
        }
    }
}
