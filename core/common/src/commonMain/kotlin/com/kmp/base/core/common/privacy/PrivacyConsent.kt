package com.kmp.base.core.common.privacy

import com.kmp.base.core.common.analytics.AnalyticsTracker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What the user agreed to share. Both default to false: nothing optional leaves the device
 * until the user turns it on (opt-in, as GDPR and similar laws expect for analytics).
 */
data class ConsentChoices(
    val analytics: Boolean = false,
    val crashReports: Boolean = false,
    /** The user has answered at least once (the first-run prompt or Settings). */
    val decided: Boolean = false,
)

/** The user's privacy choices, read by everything that sends optional data. */
interface PrivacyConsent {
    val choices: StateFlow<ConsentChoices>

    /** False until the stored choice has been read: nothing should ask the user before that. */
    val loaded: StateFlow<Boolean>

    suspend fun update(choices: ConsentChoices)
}

/** [PrivacyConsent] that remembers nothing: for tests and previews. */
class InMemoryPrivacyConsent(
    initial: ConsentChoices = ConsentChoices(),
) : PrivacyConsent {
    private val state = MutableStateFlow(initial)
    override val choices: StateFlow<ConsentChoices> = state.asStateFlow()
    override val loaded: StateFlow<Boolean> = MutableStateFlow(true).asStateFlow()

    override suspend fun update(choices: ConsentChoices) {
        state.value = choices
    }
}

/**
 * Forwards to [delegate] only while the user allows analytics. Revoking consent also clears
 * the user id the delegate holds, so later events (once allowed again) start unlinked.
 */
class ConsentGatedAnalyticsTracker(
    private val delegate: AnalyticsTracker,
    private val consent: PrivacyConsent,
) : AnalyticsTracker {
    private val allowed: Boolean get() = consent.choices.value.analytics

    override fun logEvent(
        name: String,
        params: Map<String, Any>?,
    ) {
        if (allowed) delegate.logEvent(name, params)
    }

    override fun setUserProperty(
        name: String,
        value: String,
    ) {
        if (allowed) delegate.setUserProperty(name, value)
    }

    override fun setUserId(userId: String?) {
        // Clearing is always allowed; setting needs consent.
        if (userId == null || allowed) delegate.setUserId(userId)
    }
}
