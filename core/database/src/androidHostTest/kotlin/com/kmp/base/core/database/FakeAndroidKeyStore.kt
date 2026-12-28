package com.kmp.base.core.database

import android.security.keystore.KeyGenParameterSpec
import java.io.InputStream
import java.io.OutputStream
import java.security.Key
import java.security.KeyStoreSpi
import java.security.Provider
import java.security.SecureRandom
import java.security.Security
import java.security.cert.Certificate
import java.security.spec.AlgorithmParameterSpec
import java.util.Collections
import java.util.Date
import java.util.Enumeration
import javax.crypto.KeyGeneratorSpi
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/**
 * An in-memory "AndroidKeyStore" provider, which Robolectric lacks: enough for code that creates
 * an AES key under an alias and uses it. What secure hardware does is for the on-device tests.
 */
object FakeAndroidKeyStore {
    private const val NAME = "AndroidKeyStore"
    private const val AES_KEY_BYTES = 32
    val keys = mutableMapOf<String, Key>()

    /** Makes every key read fail with this, as a restarting Keystore daemon would. */
    var failure: Exception? = null

    fun install() {
        keys.clear()
        failure = null
        Security.removeProvider(NAME)
        Security.addProvider(
            object : Provider(NAME, 1.0, "test") {
                init {
                    put("KeyStore.$NAME", Store::class.java.name)
                    put("KeyGenerator.AES", AesGenerator::class.java.name)
                }
            }
        )
    }

    fun uninstall() = Security.removeProvider(NAME)

    class AesGenerator : KeyGeneratorSpi() {
        private var alias = ""

        override fun engineInit(random: SecureRandom?) = Unit

        override fun engineInit(
            params: AlgorithmParameterSpec?,
            random: SecureRandom?
        ) {
            alias = (params as KeyGenParameterSpec).keystoreAlias
        }

        override fun engineInit(
            keysize: Int,
            random: SecureRandom?
        ) = Unit

        override fun engineGenerateKey(): SecretKey {
            val bytes = ByteArray(AES_KEY_BYTES).also { SecureRandom().nextBytes(it) }
            return SecretKeySpec(bytes, "AES").also { keys[alias] = it }
        }
    }

    @Suppress("TooManyFunctions") // KeyStoreSpi's own
    class Store : KeyStoreSpi() {
        override fun engineGetKey(
            alias: String,
            password: CharArray?
        ): Key? {
            failure?.let { throw it }
            return keys[alias]
        }

        override fun engineContainsAlias(alias: String) = alias in keys

        override fun engineDeleteEntry(alias: String) {
            keys.remove(alias)
        }

        override fun engineAliases(): Enumeration<String> = Collections.enumeration(keys.keys)

        override fun engineSize() = keys.size

        override fun engineIsKeyEntry(alias: String) = alias in keys

        override fun engineLoad(
            stream: InputStream?,
            password: CharArray?
        ) = Unit

        override fun engineGetCertificateChain(alias: String): Array<Certificate>? = null

        override fun engineGetCertificate(alias: String): Certificate? = null

        override fun engineGetCreationDate(alias: String): Date? = null

        override fun engineIsCertificateEntry(alias: String) = false

        override fun engineGetCertificateAlias(cert: Certificate?): String? = null

        override fun engineSetKeyEntry(
            alias: String?,
            key: Key?,
            password: CharArray?,
            chain: Array<out Certificate>?
        ) = error("not used")

        override fun engineSetKeyEntry(
            alias: String?,
            key: ByteArray?,
            chain: Array<out Certificate>?
        ) = error("not used")

        override fun engineSetCertificateEntry(
            alias: String?,
            cert: Certificate?
        ) = error("not used")

        override fun engineStore(
            stream: OutputStream?,
            password: CharArray?
        ) = error("not used")
    }
}
