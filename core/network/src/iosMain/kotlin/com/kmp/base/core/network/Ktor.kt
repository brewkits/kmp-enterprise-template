package com.kmp.base.core.network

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
                setHTTPMaximumConnectionsPerHost(10L)
                setHTTPShouldUsePipelining(true)
                setWaitsForConnectivity(true)
            }

            if (environment.flavor == AppFlavor.DEV) {
                handleChallenge { _, _, challenge, completionHandler ->
                    val authMethod = challenge.protectionSpace.authenticationMethod
                    if (authMethod == NSURLAuthenticationMethodServerTrust) {
                        challenge.protectionSpace.serverTrust?.let { trust ->
                            val credential = NSURLCredential.create(trust = trust)
                            completionHandler(0, credential)
                        } ?: run {
                            completionHandler(1, null)
                        }
                    } else {
                        completionHandler(1, null)
                    }
                }
            } else if (environment.flavor == AppFlavor.PRODUCTION && environment.sslPins.isNotEmpty()) {
                handleChallenge { _, _, challenge, completionHandler ->
                    val authMethod = challenge.protectionSpace.authenticationMethod
                    if (authMethod == NSURLAuthenticationMethodServerTrust) {
                        challenge.protectionSpace.serverTrust?.let { trust ->
                            if (platform.Security.SecTrustEvaluateWithError(trust, null)) {
                                val leafCert = platform.Security.SecTrustGetCertificateAtIndex(trust, 0)
                                val publicKey = leafCert?.let { platform.Security.SecCertificateCopyKey(it) }
                                val publicKeyData = publicKey?.let { platform.Security.SecKeyCopyExternalRepresentation(it, null) }

                                if (publicKeyData != null) {
                                    val serverHost = challenge.protectionSpace.host
                                    val expectedPins = environment.sslPins[serverHost] ?: environment.sslPins["*.*"] ?: emptyList()

                                    if (expectedPins.isEmpty()) {
                                        val credential = NSURLCredential.create(trust = trust)
                                        completionHandler(0, credential)
                                        return@handleChallenge
                                    }

                                    val nsData = platform.Foundation.CFBridgingRelease(publicKeyData) as platform.Foundation.NSData
                                    val bytes = ByteArray(nsData.length.toInt())
                                    if (bytes.isNotEmpty()) {
                                        bytes.usePinned { pinned ->
                                            memcpy(pinned.addressOf(0), nsData.bytes, nsData.length)
                                        }
                                    }

                                    // 🛡️ SECURITY & PERF FIX: Do not launch a detached coroutine!
                                    // Darwin's URLSession delegate queue expects a timely response.
                                    // Launching on Dispatchers.Default risks the connection timing out if the thread pool is busy.
                                    // Instead, block the current delegate queue thread using runBlocking to guarantee a synchronous response.
                                    kotlinx.coroutines.runBlocking {
                                        try {
                                            // Research Implementation: Using cryptography provider for SHA-256
                                            val hasher = dev.whyoleg.cryptography.CryptographyProvider.Default.get(
                                                dev.whyoleg.cryptography.algorithms.SHA256
                                            ).hasher()
                                            val hashBytes = hasher.hash(bytes)
                                            val hashBase64 = hashBytes.encodeBase64()
                                            val pinString = "sha256/$hashBase64"

                                            if (expectedPins.contains(pinString)) {
                                                val credential = NSURLCredential.create(trust = trust)
                                                completionHandler(0, credential)
                                            } else {
                                                platform.Foundation.NSLog(
                                                    "SSL Pinning: Pin mismatch for host $serverHost. Expected one of $expectedPins, got $pinString"
                                                )
                                                completionHandler(2, null)
                                            }
                                        } catch (e: Exception) {
                                            platform.Foundation.NSLog("SSL Pinning: Hash calculation failed - ${e.message}")
                                            completionHandler(2, null)
                                        }
                                    }
                                } else {
                                    completionHandler(2, null)
                                }
                            } else {
                                platform.Foundation.NSLog("SSL Pinning: Trust evaluation failed")
                                completionHandler(2, null)
                            }
                        } ?: completionHandler(2, null)
                    } else {
                        completionHandler(1, null)
                    }
                }
            }
        }
    }
}

actual fun randomUUID(): String = platform.Foundation.NSUUID().UUIDString()
