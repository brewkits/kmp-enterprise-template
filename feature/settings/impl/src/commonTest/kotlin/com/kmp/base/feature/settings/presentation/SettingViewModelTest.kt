package com.kmp.base.feature.settings.presentation

import com.kmp.base.core.common.util.AccountRemoval
import com.kmp.base.core.common.util.SessionManager
import com.kmp.base.core.storage.AesCrypto
import com.kmp.base.feature.settings.data.model.AppLanguage
import com.kmp.base.feature.settings.data.model.AppTheme
import com.kmp.base.feature.settings.data.repository.SettingRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
internal class SettingViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    private class FakeSessionManager : SessionManager {
        override val isLoggedIn: Boolean = true
        override val userId: String? = null

        override fun onLoginSuccess(userId: String?) = Unit

        var loggedOut = false

        override suspend fun logout() {
            loggedOut = true
        }
    }

    private class FakeSettingRepository : SettingRepository {
        override val appTheme = MutableStateFlow(AppTheme.LIGHT)
        override val appLanguage = MutableStateFlow(AppLanguage.ENGLISH)

        override suspend fun changeTheme(theme: AppTheme) {
            appTheme.value = theme
        }

        override suspend fun changeLanguage(language: AppLanguage) {
            appLanguage.value = language
        }

        override suspend fun getLanguage(): AppLanguage? = appLanguage.value

        override suspend fun getTheme(): AppTheme? = appTheme.value
    }

    private class FakeAesCrypto : AesCrypto {
        override suspend fun encrypt(plainText: String): String = "enc_$plainText"

        override suspend fun decrypt(encryptedText: String): String = encryptedText.removePrefix("enc_")
    }

    private var waiting = 0
    private var removal = AccountRemoval.DELETED
    private var deletions = 0
    private lateinit var sessionManager: FakeSessionManager
    private lateinit var settingRepository: FakeSettingRepository
    private lateinit var aesCrypto: FakeAesCrypto
    private lateinit var viewModel: SettingViewModel
    private val consent = com.kmp.base.core.common.privacy
        .InMemoryPrivacyConsent()

    @BeforeTest
    internal fun setup() {
        Dispatchers.setMain(testDispatcher)
        sessionManager = FakeSessionManager()
        settingRepository = FakeSettingRepository()
        aesCrypto = FakeAesCrypto()
        viewModel = SettingViewModel(
            sessionManager,
            settingRepository,
            aesCrypto,
            consent,
            { waiting },
            {
                deletions++
                removal
            },
            testDispatcher,
        )
    }

    @AfterTest
    internal fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    internal fun `deleting the account asks first and names what it drops`() =
        runTest(testDispatcher) {
            waiting = 2
            viewModel.requestAccountDeletion()
            advanceUntilIdle()
            assertEquals(2, viewModel.state.value.deletionWouldLose)
            assertEquals(0, deletions)

            viewModel.cancelAccountDeletion()
            advanceUntilIdle()
            assertEquals(null, viewModel.state.value.deletionWouldLose)
            assertEquals(0, deletions)
        }

    @Test
    internal fun `a refused deletion is explained and can be tried again`() =
        runTest(testDispatcher) {
            val errors = mutableListOf<String>()
            val collecting = launch {
                viewModel.sideEffect.collect { if (it is SettingSideEffect.ShowError) errors += it.message }
            }
            listOf(AccountRemoval.NOT_EMPTY, AccountRemoval.FAILED, AccountRemoval.DECLINED).forEach {
                removal = it
                viewModel.deleteAccount()
                advanceUntilIdle()
            }
            assertEquals(listOf("error_account_not_empty", "error_account_delete_failed"), errors)
            assertEquals(3, deletions)
            assertEquals(false, viewModel.state.value.isLoading)
            collecting.cancel()
        }

    @Test
    internal fun `changes theme correctly`() =
        runTest(testDispatcher) {
            viewModel.onChangeThemeClick()
            advanceUntilIdle()
            assertEquals(AppTheme.DARK, viewModel.state.value.currentTheme)

            viewModel.onChangeThemeClick()
            advanceUntilIdle()
            assertEquals(AppTheme.LIGHT, viewModel.state.value.currentTheme)
        }

    @Test
    internal fun `changes language correctly`() =
        runTest(testDispatcher) {
            viewModel.onChangeLanguageClick()
            advanceUntilIdle()
            assertEquals(AppLanguage.VIETNAMESE, viewModel.state.value.currentLanguage)

            viewModel.onChangeLanguageClick()
            advanceUntilIdle()
            assertEquals(AppLanguage.JAPANESE, viewModel.state.value.currentLanguage)
        }

    @Test
    internal fun `decrypts and shows memo`() =
        runTest(testDispatcher) {
            viewModel.decryptAndShowMemo()
            advanceUntilIdle()
            assertEquals(true, viewModel.state.value.isMemoVisible)
            assertEquals("This is a highly sensitive demo memo.", viewModel.state.value.decryptedMemo)
        }

    @Test
    internal fun `the memo is shown only after decryption and can be hidden again`() =
        runTest(testDispatcher) {
            viewModel.onSecureMemoChanged("note")
            viewModel.decryptAndShowMemo()
            advanceUntilIdle()
            assertEquals("note", viewModel.state.value.decryptedMemo)
            assertEquals(true, viewModel.state.value.isMemoVisible)

            viewModel.hideMemo()
            advanceUntilIdle()
            assertEquals("", viewModel.state.value.decryptedMemo)
            assertEquals(false, viewModel.state.value.isMemoVisible)
        }

    @Test
    internal fun `saving the memo hides the plain text`() =
        runTest(testDispatcher) {
            viewModel.onSecureMemoChanged("note")
            viewModel.decryptAndShowMemo()
            viewModel.encryptAndSaveMemo()
            advanceUntilIdle()

            assertEquals("", viewModel.state.value.decryptedMemo)
        }

    @Test
    internal fun `logout finishes without staying in the loading state`() =
        runTest(testDispatcher) {
            viewModel.logout()
            advanceUntilIdle()

            assertEquals(false, viewModel.state.value.isLoading)
        }

    @Test
    internal fun `signing out asks first only while transfers are waiting`() =
        runTest(testDispatcher) {
            waiting = 2
            viewModel.requestLogout()
            advanceUntilIdle()
            assertEquals(2, viewModel.state.value.logoutWouldLose)
            assertEquals(false, sessionManager.loggedOut)

            viewModel.cancelLogout()
            advanceUntilIdle()
            assertEquals(null, viewModel.state.value.logoutWouldLose)
            assertEquals(false, sessionManager.loggedOut)

            waiting = 0
            viewModel.requestLogout()
            advanceUntilIdle()
            assertEquals(true, sessionManager.loggedOut)
        }

    @Test
    internal fun `privacy choices start off and each switch changes only its own choice`() =
        runTest(testDispatcher) {
            advanceUntilIdle()
            assertEquals(
                com.kmp.base.core.common.privacy
                    .ConsentChoices(),
                viewModel.state.value.consent
            )

            viewModel.setAnalyticsConsent(true)
            advanceUntilIdle()
            assertEquals(true, consent.choices.value.analytics)
            assertEquals(false, consent.choices.value.crashReports)
            assertEquals(true, viewModel.state.value.consent.analytics)

            viewModel.setCrashReportConsent(true)
            viewModel.setAnalyticsConsent(false)
            advanceUntilIdle()
            assertEquals(
                com.kmp.base.core.common.privacy
                    .ConsentChoices(analytics = false, crashReports = true, decided = true),
                consent.choices.value
            )
        }
}
