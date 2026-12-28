package com.kmp.base.feature.settings.presentation

import com.kmp.base.core.common.privacy.InMemoryPrivacyConsent
import com.kmp.base.core.network.Environment
import com.kmp.base.core.ui.testing.ScreenAccessibilityTest
import com.kmp.base.feature.settings.data.model.AppLanguage
import com.kmp.base.feature.settings.data.model.AppTheme
import com.kmp.base.feature.settings.data.repository.SettingRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module

/** Labels for screen readers and room for large text; see [ScreenAccessibilityTest]. */
class SettingAccessibilityTest(
    fontScale: Float,
) : ScreenAccessibilityTest(fontScale) {
    private val settings = mockk<SettingRepository>(relaxed = true) {
        every { appTheme } returns MutableStateFlow(AppTheme.LIGHT)
        every { appLanguage } returns MutableStateFlow(AppLanguage.ENGLISH)
    }

    @Before
    fun setUp() {
        startKoin { modules(module { single { Environment.DEMO } }) }
    }

    @After
    fun tearDown() = stopKoin()

    @Test
    fun theSettingsPass() {
        val viewModel = SettingViewModel(
            sessionManager = mockk(relaxed = true),
            settingRepository = settings,
            aesCrypto = mockk(relaxed = true),
            privacyConsent = InMemoryPrivacyConsent(),
        )
        assertAccessible("Delete account") { SettingPage(viewModel) }
    }
}
