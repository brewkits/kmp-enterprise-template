package com.kmp.base.core.common.analytics

/**
 * Typed analytics event hierarchy.
 *
 * Why sealed class instead of String?
 * - Compile-time typo prevention: `UserLoggedIn` not `"user_log_in"` vs `"user_login"`
 * - Refactoring safety: rename an event = compiler finds all usages
 * - Schema enforcement: every event has exactly the right fields, no accidental missing params
 * - Privacy compliance: PII fields can be annotated/filtered centrally before sending
 *
 * Adding a new event:
 * 1. Add a data class here
 * 2. Add its serialization in [AnalyticsEvent.toEventName] / [AnalyticsEvent.toParams]
 * 3. Done — type system prevents incomplete events from compiling
 */
public sealed class AnalyticsEvent {
    public abstract fun toEventName(): String

    public abstract fun toParams(): Map<String, Any>

    // ── Auth ──────────────────────────────────────────────────────────────────

    public data class UserLoggedIn(
        public val method: LoginMethod,
        public val durationMs: Long,
    ) : AnalyticsEvent() {
        public override fun toEventName(): String = "user_logged_in"

        public override fun toParams(): Map<String, Any> =
            mapOf(
                "method" to method.name,
                "duration_ms" to durationMs,
            )
    }

    public data class LoginFailed(
        public val method: LoginMethod,
        public val reason: String,
    ) : AnalyticsEvent() {
        public override fun toEventName(): String = "login_failed"

        public override fun toParams(): Map<String, Any> =
            mapOf(
                "method" to method.name,
                "reason" to reason,
            )
    }

    public data object UserLoggedOut : AnalyticsEvent() {
        public override fun toEventName(): String = "user_logged_out"

        public override fun toParams(): Map<String, Any> = emptyMap()
    }

    public data class RateLimitTriggered(
        public val screen: String,
        public val remainingCooldownSec: Long,
    ) : AnalyticsEvent() {
        public override fun toEventName(): String = "rate_limit_triggered"

        public override fun toParams(): Map<String, Any> =
            mapOf(
                "screen" to screen,
                "remaining_cooldown_sec" to remainingCooldownSec,
            )
    }

    // ── Navigation ────────────────────────────────────────────────────────────

    public data class ScreenViewed(
        public val screenName: String,
        public val source: String? = null,
    ) : AnalyticsEvent() {
        public override fun toEventName(): String = "screen_viewed"

        public override fun toParams(): Map<String, Any> =
            buildMap {
                put("screen_name", screenName)
                source?.let { put("source", it) }
            }
    }

    public data class DeepLinkOpened(
        public val route: String,
    ) : AnalyticsEvent() {
        public override fun toEventName(): String = "deep_link_opened"

        public override fun toParams(): Map<String, Any> = mapOf("route" to route)
    }

    // ── Market ────────────────────────────────────────────────────────────────

    public data class MarketItemViewed(
        public val symbol: String,
        public val source: EntryPoint,
    ) : AnalyticsEvent() {
        public override fun toEventName(): String = "market_item_viewed"

        public override fun toParams(): Map<String, Any> =
            mapOf(
                "symbol" to symbol,
                "source" to source.name,
            )
    }

    public data class MarketSearched(
        public val query: String,
        public val resultCount: Int,
    ) : AnalyticsEvent() {
        public override fun toEventName(): String = "market_searched"

        public override fun toParams(): Map<String, Any> =
            // Not the query itself: free text typed by the user can carry personal data (names,
            // account numbers) and must not leave the device in analytics.
            mapOf(
                "query_length" to query.length,
                "result_count" to resultCount,
            )
    }

    // ── Portfolio ─────────────────────────────────────────────────────────────

    public data class PortfolioViewed(
        public val assetCount: Int,
    ) : AnalyticsEvent() {
        public override fun toEventName(): String = "portfolio_viewed"

        public override fun toParams(): Map<String, Any> = mapOf("asset_count" to assetCount)
    }

    // ── Feature Flags ─────────────────────────────────────────────────────────

    public data class FeatureToggleOverridden(
        public val featureKey: String,
        public val newValue: String,
    ) : AnalyticsEvent() {
        public override fun toEventName(): String = "feature_toggle_overridden"

        public override fun toParams(): Map<String, Any> =
            mapOf(
                "feature_key" to featureKey,
                "new_value" to newValue,
            )
    }

    public data class AbTestExposure(
        public val experimentKey: String,
        public val variant: String,
    ) : AnalyticsEvent() {
        public override fun toEventName(): String = "ab_test_exposure"

        public override fun toParams(): Map<String, Any> =
            mapOf(
                "experiment_key" to experimentKey,
                "variant" to variant,
            )
    }

    // ── Errors ────────────────────────────────────────────────────────────────

    public data class ApiErrorShown(
        public val messageKey: String?,
        public val httpCode: String?,
        public val screen: String,
    ) : AnalyticsEvent() {
        public override fun toEventName(): String = "api_error_shown"

        public override fun toParams(): Map<String, Any> =
            buildMap {
                put("screen", screen)
                messageKey?.let { put("message_key", it) }
                httpCode?.let { put("http_code", it) }
            }
    }

    public data class AppCrashRecovered(
        public val feature: String,
    ) : AnalyticsEvent() {
        public override fun toEventName(): String = "app_crash_recovered"

        public override fun toParams(): Map<String, Any> = mapOf("feature" to feature)
    }

    // ── Performance ───────────────────────────────────────────────────────────

    public data class SlowIntentDetected(
        public val viewModel: String,
        public val durationMs: Long,
    ) : AnalyticsEvent() {
        public override fun toEventName(): String = "slow_intent_detected"

        public override fun toParams(): Map<String, Any> =
            mapOf(
                "view_model" to viewModel,
                "duration_ms" to durationMs,
            )
    }
}

// ── Supporting enums ─────────────────────────────────────────────────────────

enum class LoginMethod { PASSWORD, BIOMETRIC, SSO, MAGIC_LINK }

enum class EntryPoint { SEARCH, WATCHLIST, NOTIFICATION, HOME, DEEP_LINK }
