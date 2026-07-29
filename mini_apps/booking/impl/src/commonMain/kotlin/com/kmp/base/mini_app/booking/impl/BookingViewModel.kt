package com.kmp.base.mini_app.booking.impl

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

public class BookingViewModel : AutoCloseable {
    private val job = SupervisorJob()
    private val coroutineScope = CoroutineScope(Dispatchers.Main + job)

    private val _state = MutableStateFlow(BookingState())
    public val state: StateFlow<BookingState> = _state.asStateFlow()

    public fun fetchBookings() {
        if (_state.value.isLoading) return
        coroutineScope.launch {
            _state.value = _state.value.copy(isLoading = true)
            delay(1500) // Simulate network delay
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
        println("BookingViewModel: scoped dependencies cleared via AutoCloseable")
    }
}

public data class BookingState(
    val isLoading: Boolean = false,
    val bookings: List<String> = emptyList()
)
