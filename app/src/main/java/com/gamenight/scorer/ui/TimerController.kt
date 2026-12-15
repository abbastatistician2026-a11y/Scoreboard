package com.gamenight.scorer.ui

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Vibration + beep when the timer reaches zero. */
object Alerts {
    fun timesUp(context: Context) {
        try {
            val vibrator = context.getSystemService(Vibrator::class.java)
            vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 500, 200, 500, 200, 800), -1))
        } catch (_: Exception) {
        }
        try {
            val tone = ToneGenerator(AudioManager.STREAM_ALARM, 100)
            tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 1500)
            Handler(Looper.getMainLooper()).postDelayed({ tone.release() }, 2000)
        } catch (_: Exception) {
        }
    }
}

/**
 * One countdown timer for the game currently on screen. It lives in the ViewModel, so it keeps
 * running when the phone is rotated.
 */
class TimerController(private val scope: CoroutineScope, private val onFinished: () -> Unit) {

    data class State(
        val gameId: Long = -1,
        val totalMs: Long = 0,
        val remainingMs: Long = 0,
        val running: Boolean = false,
    ) {
        val finished: Boolean get() = totalMs > 0 && remainingMs <= 0
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()
    private var job: Job? = null

    /** Prepares the timer for a game. Does nothing if it is already set up for this game. */
    fun setup(gameId: Long, seconds: Int) {
        val total = seconds * 1000L
        val s = _state.value
        if (s.gameId == gameId && s.totalMs == total) return
        job?.cancel()
        _state.value = State(gameId, total, total, false)
    }

    fun start() {
        if (_state.value.running) return
        if (_state.value.remainingMs <= 0) reset()
        val end = SystemClock.elapsedRealtime() + _state.value.remainingMs
        _state.value = _state.value.copy(running = true)
        job = scope.launch {
            while (true) {
                val left = end - SystemClock.elapsedRealtime()
                if (left <= 0) {
                    _state.value = _state.value.copy(remainingMs = 0, running = false)
                    onFinished()
                    break
                }
                _state.value = _state.value.copy(remainingMs = left)
                delay(100)
            }
        }
    }

    fun pause() {
        job?.cancel()
        _state.value = _state.value.copy(running = false)
    }

    fun reset() {
        job?.cancel()
        _state.value = _state.value.copy(remainingMs = _state.value.totalMs, running = false)
    }
}
