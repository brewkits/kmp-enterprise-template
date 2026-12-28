package com.kmp.base.core.feature

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Text and number settings, and what an experiment is told the user saw. */
class FeatureExposureTest {
    private val seen = mutableListOf<FeatureVariant>()

    private fun service(vararg remote: Pair<String, Any>) =
        RemoteFeatureToggleService(
            remote = StaticRemoteConfigProvider(remote.toMap()),
            local = LocalFeatureToggleService(),
            exposureLogger = { _, variant -> seen += variant },
        )

    @Test
    fun `texts and numbers come from the server then from here then from the default`() =
        runTest {
            val service = service("variant_promo_color" to "green", "config_max_retry" to 5L)
            assertEquals("blue", service.getString(Feature.PROMO_BANNER_COLOR))
            assertEquals(3L, service.getLong(Feature.MAX_RETRY_COUNT))

            service.setLocalStringOverride(Feature.PROMO_BANNER_COLOR, "red")
            service.setLocalLongOverride(Feature.MAX_RETRY_COUNT, 1L)
            assertEquals("red", service.getString(Feature.PROMO_BANNER_COLOR))
            assertEquals(1L, service.getLong(Feature.MAX_RETRY_COUNT))

            service.refresh()
            assertEquals("green", service.getString(Feature.PROMO_BANNER_COLOR))
            assertEquals(5L, service.getLong(Feature.MAX_RETRY_COUNT))
        }

    @Test
    fun `an exposure says which value was shown and where it came from`() =
        runTest {
            val service = service("variant_promo_color" to "green")
            service.refresh()
            service.trackExposure(Feature.PROMO_BANNER_COLOR)
            service.trackExposure(Feature.CHAT_MODULE)

            assertEquals("green", seen[0].stringValue)
            assertEquals(FeatureVariant.Source.REMOTE, seen[0].source)
            assertFalse(seen[1].boolValue)
            assertEquals(FeatureVariant.Source.DEFAULT, seen[1].source)
        }
}
