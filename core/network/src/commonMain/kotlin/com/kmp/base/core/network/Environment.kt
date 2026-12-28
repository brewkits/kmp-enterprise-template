package com.kmp.base.core.network

import io.ktor.http.Url
import kotlin.concurrent.Volatile

enum class AppFlavor {
    DEV,
    STAGING,
    PRODUCTION,
    DEMO
}

data class Environment(
    val flavor: AppFlavor,
    val baseUrl: String,
    val refreshTokenPath: String = "/v1/auth/token/refresh",
    /** Revokes the refresh token on sign-out. */
    val logoutPath: String = "/v1/auth/logout",
    /** DELETE removes the signed-in user's account for good. */
    val accountPath: String = "/v1/account",
    /** The domain whose https links open the app (App Links / Universal Links). Empty: none. */
    val linkHost: String = BuildConfig.LINK_HOST,
    /** Shown in Settings; the stores require it. Empty hides the row (never in production). */
    val privacyPolicyUrl: String = BuildConfig.PRIVACY_POLICY_URL,
    val isAndroid: Boolean = true,
    /** Store pages for the forced-update dialog; set by the composition root from build config. */
    val playStoreUrl: String = "",
    val appStoreUrl: String = "",
    val sslPins: Map<String, List<String>> = emptyMap(),
    /**
     * API key used by [HmacRequestSigner] to sign outgoing requests.
     *
     * Must be provided via Koin injection, sourced from `local.properties` (gitignored)
     * or CI environment variables. Never hardcode in source.
     *
     * In `build.gradle.kts`:
     * ```kotlin
     * buildConfigField("String", "X_API_KEY", "\"$xApiKey\"") // local.properties or X_API_KEY
     * ```
     */
    val xApiKey: String = "",
) {
    /** The backend's host name: the key its circuit breaker is shared under. */
    val host: String get() = Url(baseUrl).host

    companion object {
        /**
         * The demo app's request-signing key, set by the composition root (AppModule) on the
         * DEMO environment. Public on purpose: the in-process demo server verifies every request
         * with it, so the demo shows signing working and refusing a tampered request. It guards
         * nothing. Real keys come from the build environment, never from source.
         */
        const val DEMO_SIGNING_KEY: String = "tessly-demo-signing-key-public-not-a-secret"

        /**
         * ## SSL Certificate Pinning — Rotation Protocol
         *
         * **Always keep at least 2 pins active (current + next).** A single pin means a
         * certificate rotation locks out 100% of users until a forced app update rolls out.
         *
         * ### Pin Rotation Steps (MUST be followed before any cert change)
         *
         * 1. **Before old cert expires (≥ 30 days lead time):**
         *    - Generate or obtain the new certificate / intermediate CA.
         *    - Compute its SPKI SHA-256 pin:
         *      `openssl x509 -in new_cert.pem -pubkey -noout | openssl pkey -pubin -outform der |`
         *      `openssl dgst -sha256 -binary | base64`
         *    - Add the new pin as "pin 2" here while keeping "pin 1" (current cert).
         *    - Ship this 2-pin build via a forced update.
         * 2. **After ≥ 95% of users are on the 2-pin build:** swap the cert on the server.
         * 3. **After ≥ 95% of users are on the new cert:** remove the old pin in the next release.
         *
         * ### Emergency Fallback
         * If a cert must be rotated immediately (security incident):
         * - The backup pin (pin 2) must already be in the shipped binary — this is why
         *   the 2-pin lead-time rule is mandatory.
         * - If no backup pin was pre-shipped, the only option is removing pinning temporarily
         *   in a hotfix build while the rotation is completed. Installed apps cannot be told about
         *   that build: the minimum version is read from the host they no longer trust. They get
         *   it from the store alone.
         *
         * ### Certificate Transparency (CT)
         * A second check beside the pins: proof that a certificate was publicly logged. Android
         * makes it with an interceptor on the OkHttp engine; on iOS, App Transport Security does.
         *
         * ### Why sslPins is empty here
         * `core:network` cannot see per-platform build config (AGP BuildConfig fields on Android,
         * Info.plist on iOS — those live in `:composeApp`, which `core:network` must not depend on).
         * The real pins are injected at composition time: `AppModule`'s `single<Environment>` calls
         * `Environment.PRODUCTION.copy(sslPins = ...)` sourced from `AppBuildConfig.sslPin1/sslPin2`,
         * and fails fast at startup if those still look like placeholders. Leaving this empty (rather
         * than fake-looking values) means anything that ever uses `Environment.PRODUCTION` directly —
         * bypassing that DI override — gets pinning correctly OFF, not a false sense of pinning ON.
         */
        val PRODUCTION = Environment(
            flavor = AppFlavor.PRODUCTION,
            baseUrl = "https://api.brewkits.dev",
            xApiKey = BuildConfig.X_API_KEY,
            sslPins = emptyMap()
        )

        val DEMO = Environment(
            flavor = AppFlavor.DEMO,
            baseUrl = "https://demo.brewkits.dev",
            sslPins = emptyMap()
        )

        /**
         * Local/development backend.
         *
         * [AppFlavor.DEV] and [AppFlavor.STAGING] existed in the enum but had no corresponding
         * Environment, and AppModule only ever built `DEMO` or `PRODUCTION`. Both flavors were
         * therefore unreachable at runtime, every branch keyed on them was dead code, and there
         * was no way to run a debug build against a real backend — debug always meant the
         * offline MockNetworkEngine. These two constants are what make the flavors real.
         */
        val DEV = Environment(
            flavor = AppFlavor.DEV,
            baseUrl = "https://dev-api.brewkits.dev",
            // Signed whenever a key is configured, so signing is exercised before production.
            xApiKey = BuildConfig.X_API_KEY,
            sslPins = emptyMap()
        )

        /**
         * Pre-production backend. Pinning applies here as well as in production — see the
         * iOS `handleChallenge` block and the Android Certificate Transparency interceptor —
         * so real pins must be supplied by the composition root, exactly as for PRODUCTION.
         */
        val STAGING = Environment(
            flavor = AppFlavor.STAGING,
            baseUrl = "https://staging-api.brewkits.dev",
            xApiKey = BuildConfig.X_API_KEY,
            sslPins = emptyMap()
        )

        // No default — callers MUST inject Environment via Koin (AppModule provides it).
        // This property is kept for legacy call sites; prefer injecting Environment directly.
        // Will throw at call time if no DI-managed instance exists, making misconfiguration
        // immediately visible rather than silently routing requests to the wrong server.
        @Deprecated("Inject Environment via constructor instead of using this global accessor")
        val current: Environment get() = _current
            ?: error("Environment.current accessed before initialization. Ensure Koin AppModule is started first.")

        @Volatile
        private var _current: Environment? = null

        internal fun init(env: Environment) {
            _current = env
        }
    }
}
