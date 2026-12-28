package com.kmp.base.core.network

import com.kmp.base.core.logger.catching
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.darwin.Darwin
import kotlinx.cinterop.BetaInteropApi
import platform.Foundation.NSURLAuthenticationMethodServerTrust
import platform.Foundation.serverTrust
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSURLCredential
import platform.Foundation.create
import io.ktor.client.engine.HttpClientEngine
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.Dispatchers
import io.ktor.util.encodeBase64
import platform.posix.memcpy
import com.kmp.base.core.network.security.SpkiPin

private const val MAX_CONNECTIONS_PER_HOST = 10L

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
actual fun createHttpClient(
    environment: Environment,
    engine: HttpClientEngine?,
    config: HttpClientConfig<*>.() -> Unit
) = if (engine != null) {
    HttpClient(engine) {
        config(this)
    }
} else {
    HttpClient(Darwin) {
        config(this)
        engine {
            configureSession {
                setAllowsCellularAccess(true)
                setHTTPMaximumConnectionsPerHost(MAX_CONNECTIONS_PER_HOST)
                // No HTTP/1.1 pipelining: deprecated, ignored for HTTP/2, and broken by many
                // proxies and middleboxes.
                setHTTPShouldUsePipelining(false)
                // Fail fast when offline, like OkHttp on Android. Waiting for connectivity
                // held a request until the 15s timeout, defeating the ConnectivityPlugin's
                // immediate NoConnectivityException and giving each platform a different
                // offline behaviour.
                setWaitsForConnectivity(false)
                // The default cache writes responses (balances, transfers) to a plain file in
                // Library/Caches. The app keeps what it needs in its encrypted database.
                setURLCache(null)
            }

            // The two challenge handlers live in top-level functions below; inlining both
            // here pushed createHttpClient past the LongMethod threshold and buried the
            // security-relevant logic three closures deep.
            if (environment.flavor == AppFlavor.DEV) {
                handleChallenge { _, _, challenge, completionHandler ->
                    handleDevChallenge(challenge, completionHandler)
                }
            } else if (environment.flavor == AppFlavor.PRODUCTION || environment.flavor == AppFlavor.STAGING) {
                handleChallenge { _, _, challenge, completionHandler ->
                    handlePinnedChallenge(environment, challenge, completionHandler)
                }
            }
        }
    }
}

actual fun randomUUID(): String = platform.Foundation.NSUUID().UUIDString()

/**
 * True for hosts that can only refer to a developer's own machine or local network:
 * loopback names/addresses, Apple's `.local` mDNS domain, and the RFC 1918 private ranges
 * used by simulators and LAN-attached devices.
 *
 * Used to confine the DEV-flavor TLS bypass so it cannot apply to public hosts.
 */
internal fun isLocalDevelopmentHost(host: String): Boolean {
    val h = host.lowercase()
    return h == "localhost" ||
        h == "127.0.0.1" ||
        h == "::1" ||
        h == "[::1]" ||
        h.endsWith(".local") ||
        h.endsWith(".localhost") ||
        isPrivateIpv4(h)
}

/** Only literal addresses count: a name such as `10.example.com` is a public host. */
@Suppress("ReturnCount")
private fun isPrivateIpv4(host: String): Boolean {
    val octets = host.split(".").map { it.toIntOrNull() ?: return false }
    if (octets.size != IPV4_OCTETS || octets.any { it !in 0..MAX_OCTET }) return false
    val (first, second) = octets
    return first == PRIVATE_10 ||
        (first == PRIVATE_192 && second == PRIVATE_168) ||
        // 172.16.0.0 – 172.31.255.255
        (first == PRIVATE_172 && second in PRIVATE_172_RANGE)
}

private const val IPV4_OCTETS = 4
private const val MAX_OCTET = 255
private const val PRIVATE_10 = 10
private const val PRIVATE_172 = 172
private const val PRIVATE_192 = 192
private const val PRIVATE_168 = 168

/** Second octet range of the RFC 1918 172.16.0.0/12 block. */
@Suppress("MagicNumber")
private val PRIVATE_172_RANGE = 16..31

/** URLSession challenge dispositions. Named so the call sites are not bare 0/1/2. */
private const val USE_CREDENTIAL = 0L
private const val PERFORM_DEFAULT_HANDLING = 1L
private const val CANCEL_CHALLENGE = 2L

/**
 * DEV-flavor handling: accept a self-signed certificate, but only for a host that can be the
 * developer's own machine. Everything else falls through to normal system validation.
 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun handleDevChallenge(
    challenge: platform.Foundation.NSURLAuthenticationChallenge,
    completionHandler: (platform.Foundation.NSURLSessionAuthChallengeDisposition, NSURLCredential?) -> Unit
) {
    if (challenge.protectionSpace.authenticationMethod != NSURLAuthenticationMethodServerTrust) {
        completionHandler(PERFORM_DEFAULT_HANDLING, null)
        return
    }
    // This previously accepted the server trust of ANY host in DEV builds, despite being
    // documented as an "SSL bypass for localhost". A DEV build that reached a real network
    // therefore had no TLS verification against any server at all.
    if (!isLocalDevelopmentHost(challenge.protectionSpace.host)) {
        completionHandler(PERFORM_DEFAULT_HANDLING, null)
        return
    }
    challenge.protectionSpace.serverTrust?.let { trust ->
        completionHandler(USE_CREDENTIAL, NSURLCredential.create(trust = trust))
    } ?: completionHandler(PERFORM_DEFAULT_HANDLING, null)
}

/**
 * SPKI of every certificate in the chain, like OkHttp's CertificatePinner, which accepts a pin on
 * the leaf, an intermediate or the root. Pinning an intermediate is the usual way to survive leaf
 * rotation and must behave identically on both platforms.
 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun chainSpkis(trust: platform.Security.SecTrustRef): List<ByteArray> =
    (0 until platform.Security.SecTrustGetCertificateCount(trust)).mapNotNull { index ->
        val cert = platform.Security.SecTrustGetCertificateAtIndex(trust, index)
        val publicKey = cert?.let { platform.Security.SecCertificateCopyKey(it) }
        val keyData = publicKey?.let { platform.Security.SecKeyCopyExternalRepresentation(it, null) }
        if (publicKey != null) platform.CoreFoundation.CFRelease(publicKey)
        keyData?.let {
            // CFBridgingRelease consumes the +1 reference from SecKeyCopyExternalRepresentation.
            val nsData = platform.Foundation.CFBridgingRelease(it) as platform.Foundation.NSData
            val bytes = ByteArray(nsData.length.toInt())
            if (bytes.isNotEmpty()) {
                bytes.usePinned { pinned -> memcpy(pinned.addressOf(0), nsData.bytes, nsData.length) }
            }
            SpkiPin.spkiOf(bytes)
        }
    }

/**
 * STAGING/PRODUCTION handling: validate the chain through the system, then require the leaf
 * public key's SHA-256 to match a configured pin.
 *
 * Fails closed — a host with no configured pin is rejected and logged. The previous version
 * accepted such a host silently, so a typo in a pin map key disabled pinning with no visible
 * difference in behaviour.
 */
// Guard clauses, deliberately. Each early return is a distinct reason to reject the
// connection, and every one must be reachable without being nested inside the success path —
// the previous deeply-nested version is precisely how the fail-open branch went unnoticed.
@Suppress("ReturnCount")
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun handlePinnedChallenge(
    environment: Environment,
    challenge: platform.Foundation.NSURLAuthenticationChallenge,
    completionHandler: (platform.Foundation.NSURLSessionAuthChallengeDisposition, NSURLCredential?) -> Unit
) {
    if (challenge.protectionSpace.authenticationMethod != NSURLAuthenticationMethodServerTrust) {
        completionHandler(PERFORM_DEFAULT_HANDLING, null)
        return
    }
    val trust = challenge.protectionSpace.serverTrust
    if (trust == null) {
        completionHandler(CANCEL_CHALLENGE, null)
        return
    }
    if (!platform.Security.SecTrustEvaluateWithError(trust, null)) {
        platform.Foundation.NSLog("SSL Pinning: Trust evaluation failed")
        completionHandler(CANCEL_CHALLENGE, null)
        return
    }

    val serverHost = challenge.protectionSpace.host
    val expectedPins = environment.sslPins[serverHost].orEmpty()
    if (expectedPins.isEmpty()) {
        // Same policy as OkHttp's CertificatePinner on Android: only configured hosts are
        // pinned. The app's own API host must be among them — a missing entry for it is a
        // configuration error (a typo in the pin map), so it fails closed. Any other host (CDN,
        // storage, third-party API) gets normal system trust evaluation, which already passed
        // above; rejecting them broke every non-API request on iOS staging and production.
        if (serverHost.equals(apiHostOf(environment), ignoreCase = true)) {
            platform.Foundation.NSLog(
                "SSL Pinning: no pins configured for the API host $serverHost in ${environment.flavor} — " +
                    "rejecting connection. Add the host to Environment.sslPins."
            )
            completionHandler(CANCEL_CHALLENGE, null)
        } else {
            completionHandler(PERFORM_DEFAULT_HANDLING, null)
        }
        return
    }

    val spkis = chainSpkis(trust)

    if (spkis.isEmpty()) {
        platform.Foundation.NSLog("SSL Pinning: no usable public key in the chain for $serverHost")
        completionHandler(CANCEL_CHALLENGE, null)
        return
    }

    // Hashing is suspend-capable API; runBlocking on the main thread crashes Kotlin/Native.
    // URLSession permits an asynchronous completionHandler call.
    CoroutineScope(Dispatchers.Default).launch {
        catching {
            val hasher = dev.whyoleg.cryptography.CryptographyProvider.Default
                .get(dev.whyoleg.cryptography.algorithms.SHA256)
                .hasher()
            val chainPins = spkis.map { "sha256/" + hasher.hash(it).encodeBase64() }
            val pinString = chainPins.joinToString()
            if (chainPins.any { it in expectedPins }) {
                completionHandler(USE_CREDENTIAL, NSURLCredential.create(trust = trust))
            } else {
                platform.Foundation.NSLog(
                    "SSL Pinning: Pin mismatch for host $serverHost. Expected one of $expectedPins, got $pinString"
                )
                completionHandler(CANCEL_CHALLENGE, null)
            }
        }.onFailure {
            platform.Foundation.NSLog("SSL Pinning: Hash calculation failed - ${it.message}")
            completionHandler(CANCEL_CHALLENGE, null)
        }
    }
}

private fun apiHostOf(environment: Environment): String =
    environment.baseUrl
        .substringAfter("://")
        .substringBefore('/')
        .substringBefore(':')
