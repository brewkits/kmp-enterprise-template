package com.kmp.base.core.network

import io.ktor.client.request.get
import kotlinx.coroutines.runBlocking
import okhttp3.CertificatePinner
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.After
import org.junit.AfterClass
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import java.io.IOException
import java.security.KeyStore
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * The certificate rotation described in [Environment], rehearsed against a real TLS server: every
 * step of it, and the mistake it exists to prevent.
 */
class PinRotationTest {
    private val current = certificate()
    private val next = certificate()
    private val servers = mutableListOf<MockWebServer>()

    private fun certificate() =
        HeldCertificate
            .Builder()
            .signedBy(authority)
            .addSubjectAlternativeName("localhost")
            .build()

    @After
    fun tearDown() = servers.forEach { it.shutdown() }

    /** Calls a server that presents [served], from an app that ships [pinned]. */
    private fun call(
        served: HeldCertificate,
        vararg pinned: HeldCertificate
    ): Int {
        val identity = HandshakeCertificates.Builder().heldCertificate(served).build()
        val server = MockWebServer().also { servers += it }
        server.useHttps(identity.sslSocketFactory(), false)
        server.enqueue(MockResponse())
        val environment = Environment.DEV.copy(
            baseUrl = server.url("/").toString(),
            sslPins = mapOf("localhost" to pinned.map { CertificatePinner.pin(it.certificate) }),
        )
        val client = createHttpClient(environment, engine = null) {}
        return client.use { runBlocking { it.get(environment.baseUrl).status.value } }
    }

    @Test
    fun `nobody is locked out at any step of a planned rotation`() {
        assertEquals(200, call(served = current, current))
        assertEquals(200, call(served = current, current, next), "the update with both pins is out")
        assertEquals(200, call(served = next, current, next), "the server has the new certificate")
        assertEquals(200, call(served = next, next), "the old pin is gone")
    }

    @Test
    fun `an app that never got the second pin is locked out by the new certificate`() {
        val refused = assertFailsWith<IOException> { call(served = next, current) }
        // OkHttp then tries localhost's other address, and keeps the first refusal beside that one.
        assertContains(refused.stackTraceToString(), "Certificate pinning failure!")
    }

    companion object {
        private const val PASSWORD = "test-only"
        private val authority = HeldCertificate.Builder().certificateAuthority(0).build()
        private val trustStore = File.createTempFile("trust", ".p12")

        /**
         * The device trusts the authority, so only the pin can refuse a certificate here. Once for
         * the class: Ktor keeps the trust store of the first client it makes.
         */
        @BeforeClass
        @JvmStatic
        fun trustTheAuthority() {
            val store = KeyStore.getInstance("PKCS12").apply { load(null, null) }
            store.setCertificateEntry("ca", authority.certificate)
            trustStore.outputStream().use { store.store(it, PASSWORD.toCharArray()) }
            System.setProperty("javax.net.ssl.trustStore", trustStore.path)
            System.setProperty("javax.net.ssl.trustStorePassword", PASSWORD)
            System.setProperty("javax.net.ssl.trustStoreType", "PKCS12")
        }

        @AfterClass
        @JvmStatic
        fun restore() {
            listOf("trustStore", "trustStorePassword", "trustStoreType").forEach {
                System.clearProperty("javax.net.ssl.$it")
            }
            trustStore.delete()
        }
    }
}
