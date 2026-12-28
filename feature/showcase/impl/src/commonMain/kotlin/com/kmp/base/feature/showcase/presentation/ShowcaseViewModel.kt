package com.kmp.base.feature.showcase.presentation

import kotlin.random.Random
import kotlinx.coroutines.delay
import com.kmp.base.core.common.notification.PushNotificationDispatcher
import com.kmp.base.core.common.notification.PushPayload
import com.kmp.base.core.common.notification.PushType
import androidx.compose.runtime.Immutable
import com.kmp.base.core.common.mvi.BaseMviViewModel
import com.kmp.base.core.common.mvi.MviEvent
import com.kmp.base.core.network.resilience.CircuitBreaker
import com.kmp.base.core.network.showcase.ChaosState
import com.kmp.base.core.network.showcase.NetworkEvent
import com.kmp.base.core.network.showcase.ShowcaseTools
import com.kmp.base.feature.showcase.data.ProbeResult
import com.kmp.base.feature.showcase.data.ShowcaseProbe
import com.kmp.base.feature.showcase.data.XRay
import com.kmp.base.feature.showcase.api.SecurityFact
import com.kmp.base.feature.showcase.api.SecurityFactsSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

@Immutable
data class ShowcaseState(
    /** False in DEV, where only the inspector exists (no in-process server to inject faults). */
    val chaosAvailable: Boolean = false,
    val chaos: ChaosState = ChaosState(),
    val events: List<NetworkEvent> = emptyList(),
    val breaker: CircuitBreaker.State = CircuitBreaker.State.CLOSED,
    val probing: Boolean = false,
    val lastProbe: ProbeResult? = null,
    val labels: Boolean = false,
    val brandId: String? = null,
    /** Null until the Security tab first asks. */
    val securityFacts: List<SecurityFact>? = null,
    val readingFacts: Boolean = false,
    /** The demo backend's remote config, as served at /v1/config. */
    val serverConfig: Map<String, String> = emptyMap(),
    val pushPending: Boolean = false,
    /** Null until a test push was sent; false when no handler took it (signed out). */
    val lastPushDelivered: Boolean? = null,
) {
    val transfersPaused: Boolean get() = serverConfig[TRANSFERS_ENABLED] == "false"

    val offlineTransfers: Boolean get() = serverConfig[OFFLINE_TRANSFERS] == "true"

    val updateRequired: Boolean get() = serverConfig.containsKey(MIN_APP_VERSION)
}

/** Remote config keys; must match core:feature-toggles' Feature keys. */
internal const val TRANSFERS_ENABLED = "transfers_enabled"
internal const val OFFLINE_TRANSFERS = "offline_transfers"
internal const val MIN_APP_VERSION = "min_app_version_code"
private const val PUSH_DELAY_MS = 3_000L
private const val RADIX = 36

/** The panel has nothing to report back to the screen: every outcome lives in the state. */
sealed interface ShowcaseSideEffect

/**
 * The MVI timeline is deliberately not part of [ShowcaseState]: copying it in would be a state
 * change of this view model, recorded in the timeline, copied in again, and so on. The panel
 * reads [timeline] directly.
 */
// One public function per control in the panel, as MVI asks.
@Suppress("TooManyFunctions")
class ShowcaseViewModel(
    private val tools: ShowcaseTools,
    private val probe: ShowcaseProbe,
    private val xray: XRay,
    /** This build's version code: "require a newer version" asks for one more. */
    private val currentBuild: Long = 1L,
    /** Where a real push lands (FCM / APNs hand theirs to it); null where none is set up. */
    private val pushes: PushNotificationDispatcher? = null,
    private val securityFacts: SecurityFactsSource,
) : BaseMviViewModel<ShowcaseState, ShowcaseSideEffect>(
        initialState = ShowcaseState(chaosAvailable = tools.chaos != null),
    ) {
    val timeline: StateFlow<List<MviEvent>> = xray.timeline?.events ?: MutableStateFlow(emptyList())

    init {
        launchEffect { xray.labels.collect { on -> execute { reduce { copy(labels = on) } } } }
        launchEffect { xray.brandId.collect { id -> execute { reduce { copy(brandId = id) } } } }
        tools.serverConfig?.let { config ->
            launchEffect { config.values.collect { values -> execute { reduce { copy(serverConfig = values) } } } }
        }
        tools.chaos?.let { chaos ->
            launchEffect { chaos.state.collect { faults -> execute { reduce { copy(chaos = faults) } } } }
        }
        tools.inspector?.let { inspector ->
            launchEffect { inspector.events.collect { events -> execute { reduce { copy(events = events) } } } }
        }
    }

    fun setOffline(offline: Boolean) = tools.chaos?.setOffline(offline)

    fun setServerErrors(enabled: Boolean) = tools.chaos?.setServerErrors(enabled)

    fun setExtraLatency(millis: Long) = tools.chaos?.setExtraLatency(millis)

    fun expireNextToken() = tools.chaos?.expireNextToken()

    fun tamperNextRequest() = tools.chaos?.tamperNextRequest()

    fun clearLog() = tools.inspector?.clear()

    fun clearTimeline() = xray.timeline?.clear()

    fun setLabels(on: Boolean) = xray.setLabels(on)

    fun setBrand(id: String?) = xray.setBrand(id)

    fun readSecurityFacts() =
        execute {
            if (state.readingFacts) return@execute
            reduce { copy(readingFacts = true) }
            launchEffect(onFailure = { reduce { copy(readingFacts = false) } }) {
                val facts = securityFacts.read()
                execute { reduce { copy(readingFacts = false, securityFacts = facts) } }
            }
        }

    fun runProbe() =
        execute {
            if (state.probing) return@execute
            reduce { copy(probing = true) }
            launchEffect(onFailure = { reduce { copy(probing = false) } }) {
                val result = probe.ping()
                val breaker = probe.breakerState()
                execute { reduce { copy(probing = false, lastProbe = result, breaker = breaker) } }
            }
        }

    fun resetAll() =
        execute {
            tools.chaos?.reset()
            // The backend's config back to its defaults too: transfers on, no minimum version.
            tools.serverConfig?.let { config ->
                config.values.value.keys
                    .forEach { config.set(it, null) }
            }
            launchEffect {
                probe.resetBreaker()
                execute { reduce { copy(breaker = CircuitBreaker.State.CLOSED, lastProbe = null) } }
            }
        }

    /** The backend's kill switch for transfers; the app picks it up on its next config fetch. */
    fun setTransfersPaused(paused: Boolean) = tools.serverConfig?.set(TRANSFERS_ENABLED, if (paused) "false" else null)

    /** Off by default, as in a real app: the demo server does remember its idempotency keys. */
    fun setOfflineTransfers(enabled: Boolean) {
        tools.serverConfig?.set(OFFLINE_TRANSFERS, if (enabled) "true" else null)
    }

    /** Raises the backend's minimum version above this build: the app must force an update. */
    fun setUpdateRequired(required: Boolean) {
        val minimum = if (required) (currentBuild + 1).toString() else null
        tools.serverConfig?.set(MIN_APP_VERSION, minimum)
    }

    /**
     * What the backend sends when money arrives, delivered a few seconds later (time to leave
     * the app) through the same dispatcher as a real push: the system tray on Android, a local
     * notification on iOS. Tapping it opens the Wallet through the deep-link router.
     */
    fun sendTestPush() =
        execute {
            val dispatcher = pushes ?: return@execute
            reduce { copy(pushPending = true) }
            launchEffect {
                delay(PUSH_DELAY_MS)
                val delivered = dispatcher.dispatch(
                    PushPayload(
                        id = "demo-push-" + Random.nextLong().toString(RADIX),
                        title = "Money received",
                        body = "Ava Lindqvist sent you $25.00",
                        deepLink = "kmpbase://wallet",
                        type = PushType.DEEP_LINK,
                    ),
                )
                execute { reduce { copy(pushPending = false, lastPushDelivered = delivered) } }
            }
        }
}
