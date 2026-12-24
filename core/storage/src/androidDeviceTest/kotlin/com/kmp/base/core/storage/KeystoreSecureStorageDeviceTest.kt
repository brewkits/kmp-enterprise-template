package com.kmp.base.core.storage

import android.content.Context
import android.os.Build
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.KeyStore
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Secure storage against the real Android Keystore of the device it runs on.
 *
 * The JVM tests (androidHostTest) cover the logic with a software cipher; these cover what only
 * a device can: key generation and use in secure hardware, the bytes that actually land on
 * disk, and migration from a file written by the real EncryptedSharedPreferences.
 *
 *   ./gradlew :core:storage:connectedAndroidDeviceTest
 */
@RunWith(AndroidJUnit4::class)
class KeystoreSecureStorageDeviceTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    @Before
    fun clean() {
        context.deleteSharedPreferences(STORE_FILE)
        context.deleteSharedPreferences(LEGACY_FILE)
        listOf(AES_ALIAS, HMAC_ALIAS).forEach { runCatching { keyStore.deleteEntry(it) } }
    }

    @After
    fun tearDown() = clean()

    @Test
    fun valuesRoundTripThroughTheKeystore() =
        runBlocking {
            val storage = createSecureStorage(context)
            storage.saveString("access_token", "eyJ.device.token")
            storage.saveInt("launches", 7)
            storage.saveBoolean("onboarded", true)
            storage.saveLong("last_sync", 1_766_000_000_000L)

            // A fresh instance reads from disk and Keystore, not from any in-memory cache.
            val reopened = createSecureStorage(context)
            assertEquals("eyJ.device.token", reopened.getString("access_token"))
            assertEquals(7, reopened.getInt("launches"))
            assertEquals(true, reopened.getBoolean("onboarded"))
            assertEquals(1_766_000_000_000L, reopened.getLong("last_sync"))
        }

    @Test
    fun theFileOnDiskRevealsNeitherNamesNorValues() =
        runBlocking {
            createSecureStorage(context).saveString("access_token", "super-secret-value")

            val xml = prefsFile(STORE_FILE).readText()
            assertFalse("access_token" in xml, "entry name stored in the clear")
            assertFalse("super-secret-value" in xml, "value stored in the clear")
        }

    @Test
    fun aTamperedValueIsRejectedAndDropped() =
        runBlocking {
            val storage = createSecureStorage(context)
            storage.saveString("access_token", "original")
            val prefs = context.getSharedPreferences(STORE_FILE, Context.MODE_PRIVATE)
            val (name, value) = prefs.all.entries.single()
            val bytes = java.util.Base64
                .getDecoder()
                .decode(value as String)
            bytes[bytes.size - 1] = (bytes[bytes.size - 1].toInt() xor 0x01).toByte()
            prefs
                .edit()
                .putString(
                    name,
                    java.util.Base64
                        .getEncoder()
                        .encodeToString(bytes)
                ).commit()

            assertNull(createSecureStorage(context).getString("access_token"))
            assertFalse(prefs.contains(name))
        }

    @Test
    fun keysLiveInSecureHardware() =
        runBlocking {
            createSecureStorage(context).saveString("k", "v")

            listOf(AES_ALIAS, HMAC_ALIAS).forEach { alias ->
                val key = keyStore.getKey(alias, null) as SecretKey
                val info = SecretKeyFactory
                    .getInstance(key.algorithm, "AndroidKeyStore")
                    .getKeySpec(key, KeyInfo::class.java) as KeyInfo
                val hardware = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    info.securityLevel == KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT ||
                        info.securityLevel == KeyProperties.SECURITY_LEVEL_STRONGBOX
                } else {
                    @Suppress("DEPRECATION")
                    info.isInsideSecureHardware
                }
                // An emulator has no secure hardware; only a real device can prove this.
                if (!isEmulator()) assertTrue(hardware, "$alias is not in secure hardware")
            }
        }

    @Test
    fun theDiagnosticReportsTheKeyWithoutCreatingIt() =
        runBlocking {
            // Before the store is used the key does not exist, and asking must not create it.
            assertEquals(KeystoreProtection.NOT_CREATED, SecureStoreKeystore.protection())
            assertFalse(keyStore.containsAlias(AES_ALIAS))

            createSecureStorage(context).saveString("k", "v")

            val reported = SecureStoreKeystore.protection()
            if (isEmulator()) {
                assertTrue(reported != KeystoreProtection.NOT_CREATED && reported != KeystoreProtection.UNKNOWN)
            } else {
                assertTrue(
                    reported == KeystoreProtection.TRUSTED_ENVIRONMENT || reported == KeystoreProtection.STRONGBOX,
                    "reported $reported"
                )
            }
        }

    @Test
    fun entriesWrittenByThePreviousStorageAreMigratedOnce() =
        runBlocking {
            // Exactly how KVault 1.12 created and wrote its file.
            @Suppress("DEPRECATION")
            val legacy = EncryptedSharedPreferences.create(
                context,
                LEGACY_FILE,
                MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
            legacy
                .edit()
                .putString("access_token", "legacy-token")
                .putString("refresh_token", "legacy-refresh")
                .putInt("launches", 3)
                .putBoolean("onboarded", true)
                .putString("last_sync", "1700000000000")
                .commit()
            assertTrue(prefsFile(LEGACY_FILE).exists())

            val storage = createSecureStorage(context)
            assertEquals("legacy-token", storage.getString("access_token"))
            assertEquals("legacy-refresh", storage.getString("refresh_token"))
            assertEquals(3, storage.getInt("launches"))
            assertEquals(true, storage.getBoolean("onboarded"))
            assertEquals(1_700_000_000_000L, storage.getLong("last_sync"))
            assertFalse(prefsFile(LEGACY_FILE).exists(), "legacy file not removed after migration")
        }

    private fun prefsFile(name: String) = File(context.filesDir.parentFile, "shared_prefs/$name.xml")

    private fun isEmulator() = Build.FINGERPRINT.contains("generic") || Build.HARDWARE.contains("ranchu")

    private companion object {
        // Kept in step with SecureStorageFactory.android.kt and KeystoreEntryCipher.
        const val STORE_FILE = "secure_store_v3"
        const val LEGACY_FILE = "enterprise_secure_store_v2"
        const val AES_ALIAS = "kmpbase.secure_store.v3.aes"
        const val HMAC_ALIAS = "kmpbase.secure_store.v3.hmac"
    }
}
