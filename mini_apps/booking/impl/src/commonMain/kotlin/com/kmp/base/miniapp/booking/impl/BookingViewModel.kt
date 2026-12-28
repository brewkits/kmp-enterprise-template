package com.kmp.base.miniapp.booking.impl

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.AutoCloseable

private const val SIMULATED_NETWORK_MS = 1_500L

public class BookingViewModel : AutoCloseable {
    private val job = SupervisorJob()
    private val coroutineScope = CoroutineScope(Dispatchers.Main + job)

    private val _state = MutableStateFlow(BookingState())
    public val state: StateFlow<BookingState> = _state.asStateFlow()

    public fun fetchBookings() {
        if (_state.value.isLoading) return
        coroutineScope.launch {
            _state.value = _state.value.copy(isLoading = true)
            delay(SIMULATED_NETWORK_MS)
            _state.value = _state.value.copy(
                isLoading = false,
                bookings = listOf(
                    "Flight: Hanoi (HAN) -> Saigon (SGN) - VJ-182",
                    "Hotel: Da Nang Ocean Villa Resort (3 Nights)",
                    "Cab: Airport Transfer (Driver: Nguyen Van A)"
                )
            )
        }
    }

    public fun clear() {
        job.cancel()
    }

    override fun close() {
        clear()
    }
}

public data class BookingState(
    val isLoading: Boolean = false,
    val bookings: List<String> = emptyList()
)
