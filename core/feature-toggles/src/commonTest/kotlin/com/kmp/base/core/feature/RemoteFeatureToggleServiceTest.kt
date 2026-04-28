package com.kmp.base.core.feature

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RemoteFeatureToggleServiceTest {
    private fun buildService(
        remoteValues: Map<String, Boolean> = emptyMap(),
        localValues: Map<Feature, Boolean> = emptyMap(),
        refreshSucceeds: Boolean = true,
    ): RemoteFeatureToggleService {
        val remote = StaticRemoteConfigProvider(remoteValues.mapKeys { it.key })
        val local = LocalFeatureToggleService().apply {
            localValues.forEach { (feature, enabled) -> setEnabled(feature, enabled) }
        }
        return RemoteFeatureToggleService(remote = remote, local = local)
    }

    @Test
    fun `remote true overrides local false`() =
        runTest {
            val service = buildService(
                remoteValues = mapOf(Feature.DARK_MODE.key to true),
                localValues = mapOf(Feature.DARK_MODE to false)
            )
            service.refresh()

            assertTrue(service.isEnabled(Feature.DARK_MODE))
        }

    @Test
    fun `remote false overrides local true`() =
        runTest {
            val service = buildService(
                remoteValues = mapOf(Feature.CHAT_MODULE.key to false),
                localValues = mapOf(Feature.CHAT_MODULE to true)
            )
            service.refresh()

            assertFalse(service.isEnabled(Feature.CHAT_MODULE))
        }

    @Test
    fun `falls back to local when remote has no value for feature`() =
        runTest {
            val service = buildService(
                remoteValues = emptyMap(),
                localValues = mapOf(Feature.EXPERIMENTAL_UI to true)
            )
            service.refresh()

            assertTrue(service.isEnabled(Feature.EXPERIMENTAL_UI))
        }

    @Test
    fun `defaults to false when both remote and local are absent`() =
        runTest {
            val service = buildService()
            service.refresh()

            assertFalse(service.isEnabled(Feature.CHAT_MODULE))
        }

    @Test
    fun `setLocalOverride applies after remote is absent`() =
        runTest {
            val service = buildService()
            service.refresh()

            assertFalse(service.isEnabled(Feature.DARK_MODE))

            service.setLocalOverride(Feature.DARK_MODE, true)
            assertTrue(service.isEnabled(Feature.DARK_MODE))
        }

    @Test
    fun `refresh updates cached remote values`() =
        runTest {
            val provider = StaticRemoteConfigProvider(mutableMapOf(Feature.CHAT_MODULE.key to false))
            val service = RemoteFeatureToggleService(remote = provider, local = LocalFeatureToggleService())

            service.refresh()
            assertFalse(service.isEnabled(Feature.CHAT_MODULE))

            // Simulate server changing the flag
            provider.setOverride(Feature.CHAT_MODULE.key, true)
            service.refresh()
            assertTrue(service.isEnabled(Feature.CHAT_MODULE))
        }

    @Test
    fun `refresh failure leaves previous cached values unchanged`() =
        runTest {
            val failingRemote = object : RemoteConfigProvider {
                private var callCount = 0

                override suspend fun refresh(): Boolean {
                    callCount++
                    return callCount == 1 // succeeds first, fails after
                }

                override suspend fun getBoolean(key: String) = if (key == Feature.DARK_MODE.key) true else null

                override suspend fun getString(key: String) = null

                override suspend fun getLong(key: String) = null
            }

            val service = RemoteFeatureToggleService(remote = failingRemote, local = LocalFeatureToggleService())
            service.refresh() // populates cache with DARK_MODE = true
            assertTrue(service.isEnabled(Feature.DARK_MODE))

            service.refresh() // fails — cache should remain
            assertTrue(service.isEnabled(Feature.DARK_MODE), "Cached value must survive a refresh failure")
        }
}
