package com.kmp.base.core.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import okhttp3.CertificatePinner
import okhttp3.ConnectionPool
import okhttp3.Protocol
import java.util.concurrent.TimeUnit
import com.appmattus.certificatetransparency.certificateTransparencyInterceptor

private const val MAX_IDLE_CONNECTIONS = 10
private const val KEEP_ALIVE_MINUTES = 5L

/**
 * Creates an Android HttpClient using OkHttp engine.
 *
 * ## SSL/TLS Certificate Handling
 *
 * This implementation uses the **standard Android certificate trust system**.
 * For development with self-signed certificates, configure Network Security Config
 * in your **app module** (not in this core library):
 *
 * ### Step 1: Create `app/src/main/res/xml/network_security_config.xml`
 * ```xml
 * <?xml version="1.0" encoding="utf-8"?>
 * <network-security-config>
 *     <!-- Debug-only: Trust user-installed certificates (for Charles Proxy, mitmproxy, etc.) -->
 *     <debug-overrides>
 *         <trust-anchors>
 *             <certificates src="user" />
 *             <certificates src="system" />
 *         </trust-anchors>
 *     </debug-overrides>
 *
 *     <!-- Production: Only trust system certificates (default behavior) -->
 *     <base-config cleartextTrafficPermitted="false">
 *         <trust-anchors>
 *             <certificates src="system" />
 *         </trust-anchors>
 *     </base-config>
 * </network-security-config>
 * ```
 *
 * ### Step 2: Reference in `app/src/main/AndroidManifest.xml`
 * ```xml
 * <application
 *     android:networkSecurityConfig="@xml/network_security_config"
 *     ...>
 * ```
 *
 * ### Benefits
 * - **Secure by default**: Release builds automatically use system certificates only
 * - **No code bypass**: Security managed by Android OS, not application code
 * - **Auditable**: Configuration visible in XML, not hidden in bytecode
 * - **No ProGuard tricks**: No need to strip security-sensitive code at build time
 *
 * ### Alternative: SSL Pinning (Advanced)
 * For APIs requiring certificate pinning, use OkHttp's CertificatePinner:
 * ```kotlin
 * // In app layer DI configuration
 * single<NetworkClient> {
 *     val certificatePinner = CertificatePinner.Builder()
 *         .add("api.yourproject.com", "sha256/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
 *         .build()
 *
 *     NetworkClient(
 *         // ... configure with custom OkHttpClient that uses certificatePinner
 *     )
 * }
 * ```
 *
 * @param environment API environment configuration (flavor + baseUrl)
 * @param config Ktor client configuration block
 * @return Configured HttpClient instance
 */
actual fun createHttpClient(
    environment: Environment,
    engine: HttpClientEngine?,
    config: HttpClientConfig<*>.() -> Unit
) = if (engine != null) {
    HttpClient(engine) {
        config(this)
    }
} else {
    HttpClient(OkHttp) {
        config(this)
        engine {
            config {
                retryOnConnectionFailure(true)

                // Explicit HTTP/2 + HTTP/1.1 protocol list.
                // OkHttp enables HTTP/2 by default when the server supports ALPN, but being
                // explicit documents intent and prevents regressions if the default changes.
                protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))

                // Connection pool: keep up to 10 alive connections for 5 minutes.
                // The OkHttp default (5 connections, 5 min) is tuned for mobile apps;
                // 10 connections is more appropriate for apps with many concurrent API calls
                // (e.g. a chat + user profile + feed loading in parallel on the home screen).
                connectionPool(ConnectionPool(MAX_IDLE_CONNECTIONS, KEEP_ALIVE_MINUTES, TimeUnit.MINUTES))

                // Enterprise Security: Certificate Transparency (CT)
                // Verifies that the certificate has been publicly logged, preventing spoofing
                // by compromised Certificate Authorities even if pinning is bypassed or disabled.
                if (environment.flavor != AppFlavor.DEV) {
                    addNetworkInterceptor(certificateTransparencyInterceptor())
                }

                // Enterprise Security: Dynamic SSL Pinning based on Environment
                if (environment.sslPins.isNotEmpty()) {
                    val pinnerBuilder = CertificatePinner.Builder()
                    environment.sslPins.forEach { (pattern, pins) ->
                        pins.forEach { pin ->
                            // Fail closed, as iOS does. Silently skipping a placeholder pin would
                            // turn pinning OFF for a build that is configured to have it.
                            require(!pin.contains("PLACEHOLDER", ignoreCase = true) && pin.isNotBlank()) {
                                "SSL pin for '$pattern' is a placeholder or empty; set SSL_PIN_1/SSL_PIN_2."
                            }
                            pinnerBuilder.add(pattern, pin)
                        }
                    }
                    certificatePinner(pinnerBuilder.build())
                }
            }
        }
    }
}

actual fun randomUUID(): String =
    java.util.UUID
        .randomUUID()
        .toString()
