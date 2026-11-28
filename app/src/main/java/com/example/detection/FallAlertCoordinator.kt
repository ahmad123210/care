package com.example.detection

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * After a suspected fall the person gets [countdownSeconds] to answer "I'm OK"
 * (on screen or from the notification). Without an answer the fall is confirmed
 * and caregivers are alerted. Shared by the monitoring service and the UI.
 */
object FallAlertCoordinator {

    sealed interface State {
        data object Idle : State
        data class Pending(val secondsLeft: Int) : State
        data class Confirmed(val at: Long) : State
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    private var job: Job? = null

    /** How long a confirmed fall stays flagged on the device document. */
    const val CONFIRMED_HOLD_MS = 2 * 60 * 1000L

    fun onSuspectedFall(scope: CoroutineScope, countdownSeconds: Int = 30, onConfirmed: () -> Unit) {
        if (_state.value !is State.Idle) return
        job?.cancel()
        job = scope.launch {
            for (s in countdownSeconds downTo 1) {
                _state.value = State.Pending(s)
                delay(1_000L)
            }
            _state.value = State.Confirmed(System.currentTimeMillis())
            onConfirmed()
            delay(CONFIRMED_HOLD_MS)
            _state.value = State.Idle
        }
    }

    /** The person answered "I'm OK" (or a caregiver cleared the alert). */
    fun cancel() {
        job?.cancel()
        job = null
        _state.value = State.Idle
    }

    val isConfirmed: Boolean get() = _state.value is State.Confirmed
}
