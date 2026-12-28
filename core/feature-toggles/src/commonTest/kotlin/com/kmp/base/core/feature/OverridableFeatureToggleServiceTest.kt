package com.kmp.base.core.feature

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class FakeSecureStorage : com.kmp.base.core.storage.SecureStorage {
    private val map = mutableMapOf<String, Any>()

    override suspend fun saveString(
        key: String,
        value: String
    ) {
        map[key] = value
    }

    override suspend fun getString(key: String): String? = map[key] as? String

    override suspend fun saveBoolean(
        key: String,
        value: Boolean
    ) {
        map[key] = value
    }

    override suspend fun getBoolean(key: String): Boolean? = map[key] as? Boolean

    override suspend fun saveLong(
        key: String,
        value: Long
    ) {
        map[key] = value
    }

    override suspend fun getLong(key: String): Long? = map[key] as? Long

    override suspend fun remove(key: String) {
        map.remove(key)
    }

    override suspend fun clear() {
        map.clear()
    }

    override suspend fun exists(key: String): Boolean = map.containsKey(key)
}

class OverridableFeatureToggleServiceTest {
    private fun buildService(
        remoteBool: Map<String, Boolean> = emptyMap(),
        storage: FakeSecureStorage = FakeSecureStorage(),
    ): OverridableFeatureToggleService {
        val remote = StaticRemoteConfigProvider(remoteBool.toMutableMap<String, Any>())
        val delegate = RemoteFeatureToggleService(remote = remote, local = LocalFeatureToggleService())
        return OverridableFeatureToggleService(delegate, storage)
    }

    // ── Override priority ──────────────────────────────────────────────────────

    @Test
    fun `override takes priority over remote value`() =
        runTest {
            val service = buildService(remoteBool = mapOf(Feature.DARK_MODE.key to false))
            service.refresh() // populates remote cache with DARK_MODE = false

            service.overrides.setBoolOverride(Feature.DARK_MODE, true)
            assertTrue(service.isEnabled(Feature.DARK_MODE))
        }

    @Test
    fun `no override falls through to remote delegate`() =
        runTest {
            val service = buildService(remoteBool = mapOf(Feature.DARK_MODE.key to true))
            service.refresh()

            assertFalse(service.overrides.hasOverride(Feature.DARK_MODE))
            assertTrue(service.isEnabled(Feature.DARK_MODE))
        }

    @Test
    fun `clearOverride removes override and falls back to delegate`() =
        runTest {
            val service = buildService(remoteBool = mapOf(Feature.DARK_MODE.key to false))
            service.refresh()

            service.overrides.setBoolOverride(Feature.DARK_MODE, true)
            assertTrue(service.isEnabled(Feature.DARK_MODE))

            service.overrides.clearOverride(Feature.DARK_MODE)
            assertFalse(service.isEnabled(Feature.DARK_MODE))
            assertFalse(service.overrides.hasOverride(Feature.DARK_MODE))
        }

    @Test
    fun `clearAllOverrides removes all overrides`() =
        runTest {
            val service = buildService()

            service.overrides.setBoolOverride(Feature.DARK_MODE, true)
            service.overrides.setBoolOverride(Feature.CHAT_MODULE, true)
            assertTrue(service.isEnabled(Feature.DARK_MODE))
            assertTrue(service.isEnabled(Feature.CHAT_MODULE))

            service.overrides.clearAllOverrides()
            assertFalse(service.isEnabled(Feature.DARK_MODE))
            assertFalse(service.isEnabled(Feature.CHAT_MODULE))
        }

    // ── String and Long overrides ──────────────────────────────────────────────

    @Test
    fun `string override takes priority over default`() =
        runTest {
            val service = buildService()

            service.overrides.setStringOverride(Feature.PROMO_BANNER_COLOR, "red")
            assertEquals("red", service.getString(Feature.PROMO_BANNER_COLOR))
        }

    @Test
    fun `long override takes priority over default`() =
        runTest {
            val service = buildService()

            service.overrides.setLongOverride(Feature.MAX_RETRY_COUNT, 10L)
            assertEquals(10L, service.getLong(Feature.MAX_RETRY_COUNT))
        }

    @Test
    fun `default string returned when no override and no remote value`() =
        runTest {
            val service = buildService()
            // PROMO_BANNER_COLOR default is "blue"
            assertEquals("blue", service.getString(Feature.PROMO_BANNER_COLOR))
        }

    @Test
    fun `default long returned when no override and no remote value`() =
        runTest {
            val service = buildService()
            // MAX_RETRY_COUNT default is 3
            assertEquals(3L, service.getLong(Feature.MAX_RETRY_COUNT))
        }

    // ── SecureStorage persistence ──────────────────────────────────────────────

    @Test
    fun `setBoolOverride persists to storage`() =
        runTest {
            val storage = FakeSecureStorage()
            val service = buildService(storage = storage)

            service.overrides.setBoolOverride(Feature.DARK_MODE, true)
            assertEquals(true, storage.getBoolean("ft_bool_${Feature.DARK_MODE.key}"))
        }

    @Test
    fun `setStringOverride persists to storage`() =
        runTest {
            val storage = FakeSecureStorage()
            val service = buildService(storage = storage)

            service.overrides.setStringOverride(Feature.PROMO_BANNER_COLOR, "green")
            assertEquals("green", storage.getString("ft_str_${Feature.PROMO_BANNER_COLOR.key}"))
        }

    @Test
    fun `setLongOverride persists to storage`() =
        runTest {
            val storage = FakeSecureStorage()
            val service = buildService(storage = storage)

            service.overrides.setLongOverride(Feature.MAX_RETRY_COUNT, 7L)
            assertEquals(7L, storage.getLong("ft_long_${Feature.MAX_RETRY_COUNT.key}"))
        }

    @Test
    fun `loadOverrides restores all types from storage`() =
        runTest {
            val storage = FakeSecureStorage()
            storage.saveBoolean("ft_bool_${Feature.DARK_MODE.key}", true)
            storage.saveString("ft_str_${Feature.PROMO_BANNER_COLOR.key}", "purple")
            storage.saveLong("ft_long_${Feature.MAX_RETRY_COUNT.key}", 9L)

            val service = buildService(storage = storage)
            service.loadOverrides()

            assertTrue(service.isEnabled(Feature.DARK_MODE))
            assertEquals("purple", service.getString(Feature.PROMO_BANNER_COLOR))
            assertEquals(9L, service.getLong(Feature.MAX_RETRY_COUNT))
        }

    @Test
    fun `clearOverride removes key from storage`() =
        runTest {
            val storage = FakeSecureStorage()
            val service = buildService(storage = storage)

            service.overrides.setBoolOverride(Feature.DARK_MODE, true)
            service.overrides.clearOverride(Feature.DARK_MODE)

            assertNull(storage.getBoolean("ft_bool_${Feature.DARK_MODE.key}"))
        }

    @Test
    fun `clearAllOverrides clears all types from storage`() =
        runTest {
            val storage = FakeSecureStorage()
            val service = buildService(storage = storage)

            service.overrides.setBoolOverride(Feature.DARK_MODE, true)
            service.overrides.setStringOverride(Feature.PROMO_BANNER_COLOR, "black")
            service.overrides.setLongOverride(Feature.MAX_RETRY_COUNT, 1L)

            service.overrides.clearAllOverrides()

            assertNull(storage.getBoolean("ft_bool_${Feature.DARK_MODE.key}"))
            assertNull(storage.getString("ft_str_${Feature.PROMO_BANNER_COLOR.key}"))
            assertNull(storage.getLong("ft_long_${Feature.MAX_RETRY_COUNT.key}"))
        }

    // ── getOverrideVariant ────────────────────────────────────────────────────

    @Test
    fun `getOverrideVariant returns null when no override is set`() =
        runTest {
            val service = buildService()
            assertNull(service.overrides.getOverrideVariant(Feature.DARK_MODE))
        }

    @Test
    fun `getOverrideVariant returns LOCAL_OVERRIDE variant when bool is overridden`() =
        runTest {
            val service = buildService()

            service.overrides.setBoolOverride(Feature.DARK_MODE, true)
            val variant = service.overrides.getOverrideVariant(Feature.DARK_MODE)

            assertNotNull(variant)
            assertEquals(FeatureVariant.Source.LOCAL_OVERRIDE, variant.source)
            assertTrue(variant.boolValue)
        }

    // ── hasOverride ───────────────────────────────────────────────────────────

    @Test
    fun `hasOverride detects string override`() =
        runTest {
            val service = buildService()
            assertFalse(service.overrides.hasOverride(Feature.PROMO_BANNER_COLOR))

            service.overrides.setStringOverride(Feature.PROMO_BANNER_COLOR, "orange")
            assertTrue(service.overrides.hasOverride(Feature.PROMO_BANNER_COLOR))
        }

    @Test
    fun `hasOverride detects long override`() =
        runTest {
            val service = buildService()
            assertFalse(service.overrides.hasOverride(Feature.MAX_RETRY_COUNT))

            service.overrides.setLongOverride(Feature.MAX_RETRY_COUNT, 5L)
            assertTrue(service.overrides.hasOverride(Feature.MAX_RETRY_COUNT))
        }

    @Test
    fun `fresh service has no overrides before loadOverrides`() =
        runTest {
            val storage = FakeSecureStorage()
            storage.saveBoolean("ft_bool_${Feature.DARK_MODE.key}", true)

            val service = buildService(storage = storage)
            // loadOverrides NOT called — override should not be visible yet
            assertFalse(service.isEnabled(Feature.DARK_MODE))
        }

    @Test
    fun `release builds ignore stored overrides`() =
        runTest {
            val storage = FakeSecureStorage()
            // An override left in storage (e.g. MIN_APP_VERSION = 0 to dodge a forced update).
            buildService(storage = storage).overrides.setLongOverride(Feature.MIN_APP_VERSION, 0L)
            val remote = StaticRemoteConfigProvider(mutableMapOf<String, Any>(Feature.MIN_APP_VERSION.key to 42L))
            val delegate = RemoteFeatureToggleService(remote = remote, local = LocalFeatureToggleService())
            val release = OverridableFeatureToggleService(delegate, storage, overridesEnabled = false)

            release.refresh()
            release.loadOverrides()
            release.overrides.setBoolOverride(Feature.DARK_MODE, true)

            assertFalse(release.overrides.hasOverride(Feature.MIN_APP_VERSION))
            assertFalse(release.overrides.hasOverride(Feature.DARK_MODE))
            kotlin.test.assertEquals(42L, release.getLong(Feature.MIN_APP_VERSION))
        }
}
