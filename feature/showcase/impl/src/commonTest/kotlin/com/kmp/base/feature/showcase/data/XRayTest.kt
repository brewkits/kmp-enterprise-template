package com.kmp.base.feature.showcase.data

import com.kmp.base.core.common.mvi.GlobalMviObserver
import com.kmp.base.core.network.Environment
import com.kmp.base.core.network.showcase.ShowcaseTools
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class XRayTest {
    @AfterTest
    fun tearDown() {
        GlobalMviObserver.timeline = null
    }

    @Test
    fun showcaseBuildsInstallTheMviTimeline() {
        for (environment in listOf(Environment.DEMO, Environment.DEV)) {
            val xray = XRay.install(ShowcaseTools.forEnvironment(environment))
            assertNotNull(xray.timeline)
            assertSame(xray.timeline, GlobalMviObserver.timeline)
            xray.setLabels(true)
            assertTrue(xray.labels.value)
            xray.setBrand("ember")
            kotlin.test.assertEquals("ember", xray.brandId.value)
        }
    }

    @Test
    fun stagingAndProductionRecordNothingAndCannotShowLabels() {
        for (environment in listOf(Environment.STAGING, Environment.PRODUCTION)) {
            GlobalMviObserver.timeline = null
            val xray = XRay.install(ShowcaseTools.forEnvironment(environment))
            assertNull(xray.timeline)
            assertNull(GlobalMviObserver.timeline)
            xray.setLabels(true)
            assertFalse(xray.labels.value)
            xray.setBrand("ember")
            assertNull(xray.brandId.value)
        }
    }
}
