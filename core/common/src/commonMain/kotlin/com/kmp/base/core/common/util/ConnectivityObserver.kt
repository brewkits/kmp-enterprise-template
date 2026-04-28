package com.kmp.base.core.common.util

import kotlinx.coroutines.flow.StateFlow

/**
 * Interface to monitor network connectivity status.
 */
interface ConnectivityObserver {
    val isConnected: StateFlow<Boolean>
}
