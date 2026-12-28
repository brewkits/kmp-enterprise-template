package com.kmp.base.app

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Hands deep links from the platform layer to the [AppViewModel] that is actually on screen.
 *
 * AppViewModel is a Koin `viewModel {}` definition, so resolving it with `get()` from outside the
 * Compose tree (as iOS did) creates a fresh, unobserved instance and the link is silently lost.
 * This singleton holds the latest link until the live view model takes it, which also covers a
 * cold start where the link arrives before the UI exists.
 */
class DeepLinkInbox {
    private val _pending = MutableStateFlow<String?>(null)
    val pending: StateFlow<String?> = _pending.asStateFlow()

    fun post(uri: String) {
        _pending.value = uri
    }

    /** Takes [uri] only if it is still the pending one, so a newer link is never dropped. */
    fun consume(uri: String) {
        _pending.compareAndSet(uri, null)
    }
}
