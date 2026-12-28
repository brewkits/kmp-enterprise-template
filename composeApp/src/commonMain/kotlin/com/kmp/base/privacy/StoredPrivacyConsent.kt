package com.kmp.base.privacy

import com.kmp.base.core.common.privacy.ConsentChoices
import com.kmp.base.core.common.privacy.PrivacyConsent
import com.kmp.base.core.storage.SecureStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Whether crash reports may be sent, and every later change. Silent until the stored choice is
 * read, so an SDK that keeps its own copy is not switched off for a moment at each launch.
 */
fun PrivacyConsent.crashReportChoice(): Flow<Boolean> =
    flow {
        loaded.first { it }
        emitAll(choices.map { it.crashReports }.distinctUntilChanged())
    }

/**
 * The user's privacy choices, kept in the app's encrypted storage. [applyToSdks] is told about
 * every change, and once at startup, so third-party SDKs (Firebase) collect only what is allowed.
 *
 * Until the stored choice is read, everything is off: an event sent in the first milliseconds
 * after launch is dropped rather than sent without consent.
 */
class StoredPrivacyConsent(
    private val storage: SecureStorage,
    scope: CoroutineScope,
    private val applyToSdks: (ConsentChoices) -> Unit,
) : PrivacyConsent {
    private val state = MutableStateFlow(ConsentChoices())
    override val choices: StateFlow<ConsentChoices> = state.asStateFlow()
    private val readDone = MutableStateFlow(false)
    override val loaded: StateFlow<Boolean> = readDone.asStateFlow()

    init {
        scope.launch {
            val stored = ConsentChoices(
                analytics = storage.getBoolean(ANALYTICS_KEY) ?: false,
                crashReports = storage.getBoolean(CRASH_REPORTS_KEY) ?: false,
                decided = storage.getBoolean(DECIDED_KEY) ?: false,
            )
            state.value = stored
            readDone.value = true
            applyToSdks(stored)
        }
    }

    override suspend fun update(choices: ConsentChoices) {
        storage.saveBoolean(ANALYTICS_KEY, choices.analytics)
        storage.saveBoolean(CRASH_REPORTS_KEY, choices.crashReports)
        storage.saveBoolean(DECIDED_KEY, choices.decided)
        state.value = choices
        applyToSdks(choices)
    }

    private companion object {
        const val ANALYTICS_KEY = "privacy.consent.analytics"
        const val CRASH_REPORTS_KEY = "privacy.consent.crash_reports"
        const val DECIDED_KEY = "privacy.consent.decided"
    }
}
