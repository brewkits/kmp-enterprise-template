package com.kmp.base.core.common.security

import android.content.Context
import android.content.pm.PackageInfo
import androidx.test.core.app.ApplicationProvider
import com.kmp.base.core.common.platform.AppContextProvider
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowBuild
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class RootDetectionTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before
    fun setUp() {
        AppContextProvider.init(context)
        ShadowBuild.setTags("release-keys")
    }

    @Test
    fun `an ordinary device raises nothing`() {
        assertEquals(emptyList(), SecurityChecker().detectThreats())
        assertFalse(SecurityChecker().isCompromised())
    }

    @Test
    fun `a root manager is noticed`() {
        shadowOf(context.packageManager).installPackage(PackageInfo().apply { packageName = "com.topjohnwu.magisk" })
        assertEquals(listOf(SecurityThreat.DANGEROUS_APP_INSTALLED), SecurityChecker().detectThreats())
        assertTrue(SecurityChecker().isCompromised())
    }

    @Test
    fun `a system signed with public test keys is noticed`() {
        ShadowBuild.setTags("test-keys")
        assertEquals(listOf(SecurityThreat.TEST_KEYS_BUILD), SecurityChecker().detectThreats())
    }
}
