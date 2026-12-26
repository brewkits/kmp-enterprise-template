package com.kmp.base.feature.settings.presentation

import androidx.compose.runtime.Immutable
import com.kmp.base.core.common.mvi.BaseMviViewModel
import com.kmp.base.core.common.privacy.ConsentChoices
import com.kmp.base.core.common.privacy.PrivacyConsent
import kotlinx.coroutines.sync.withLock
import com.kmp.base.core.common.util.SessionManager
import com.kmp.base.core.storage.AesCrypto
import com.kmp.base.feature.settings.data.model.AppLanguage
import com.kmp.base.feature.settings.data.model.AppTheme
import com.kmp.base.feature.settings.data.repository.SettingRepository

@Immutable
data class SettingState(
    val version: String = "",
    val isLoading: Boolean = false,
    val currentTheme: AppTheme = AppTheme.LIGHT,
    val currentLanguage: AppLanguage = AppLanguage.ENGLISH,
    val secureMemo: String = "This is a highly sensitive demo memo.",
    val decryptedMemo: String = "",
    val isMemoVisible: Boolean = false,
    /** What the user agreed to share; both off until they opt in. */
    val consent: ConsentChoices = ConsentChoices(),
)

sealed class SettingSideEffect {
    data object LogoutSuccess : SettingSideEffect()

    data class ShowError(
        val message: String
    ) : SettingSideEffect()

    data object NavigateToEmailSignature : SettingSideEffect()

    data object NavigateToNotificationSetting : SettingSideEffect()

    data object NavigateToRateApp : SettingSideEffect()

    data class ShowToast(
        val message: String
    ) : SettingSideEffect()
}

@OptIn(com.kmp.base.core.common.mvi.UnsafeMviApi::class)
class SettingViewModel(
    private val sessionManager: SessionManager,
    private val settingRepository: SettingRepository,
    private val aesCrypto: AesCrypto,
    private val privacyConsent: PrivacyConsent,
    backgroundDispatcher: kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.Default
) : BaseMviViewModel<SettingState, SettingSideEffect>(
        initialState = SettingState(),
        backgroundDispatcher = backgroundDispatcher
    ) {
    init {
        launchEffect {
            privacyConsent.choices.collect { choices -> reduceState { copy(consent = choices) } }
        }
        // Use launchEffect so these collectors run on the shared viewModelScope (KMP-safe)
        // instead of importing platform-specific viewModelScope directly.
        launchEffect {
            settingRepository.appTheme.collect { theme ->
                reduceState { copy(currentTheme = theme) }
            }
        }
        launchEffect {
            settingRepository.appLanguage.collect { language ->
                reduceState { copy(currentLanguage = language) }
            }
        }
    }

    fun onSecureMemoChanged(text: String) =
        execute {
            reduce { copy(secureMemo = text) }
        }

    fun encryptAndSaveMemo() =
        execute {
            if (state.secureMemo.isBlank()) return@execute
            try {
                val encrypted = aesCrypto.encrypt(state.secureMemo)
                postSideEffect(SettingSideEffect.ShowToast("Encrypted with AES-256: ${encrypted.take(10)}..."))
                reduce { copy(isMemoVisible = false, decryptedMemo = "") }
            } catch (e: Exception) {
                postSideEffect(SettingSideEffect.ShowError("Encryption failed"))
            }
        }

    fun decryptAndShowMemo() =
        execute {
            try {
                val encrypted = aesCrypto.encrypt(state.secureMemo)
                val decrypted = aesCrypto.decrypt(encrypted)
                reduce { copy(decryptedMemo = decrypted, isMemoVisible = true) }
            } catch (e: Exception) {
                postSideEffect(SettingSideEffect.ShowError("Decryption failed: Secure key might be invalid"))
            }
        }

    fun hideMemo() =
        execute {
            reduce { copy(isMemoVisible = false, decryptedMemo = "") }
        }

    fun logout() =
        execute {
            reduce { copy(isLoading = true) }
            // Wipes the database and tokens, so it must not hold the intent queue.
            launchEffect {
                try {
                    sessionManager.logout()
                    execute { postSideEffect(SettingSideEffect.LogoutSuccess) }
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    // A message key, resolved to localised text by the UI; never e.message, which is
                    // internal detail and not translated.
                    com.kmp.base.core.logger.AppLogger
                        .e("SettingViewModel", "Logout failed", e)
                    execute { postSideEffect(SettingSideEffect.ShowError("error_generic")) }
                } finally {
                    execute { reduce { copy(isLoading = false) } }
                }
            }
        }

    fun onChangeLanguageClick() =
        execute {
            val currentLang = settingRepository.appLanguage.value
            val newLang = when (currentLang) {
                AppLanguage.JAPANESE -> AppLanguage.ENGLISH
                AppLanguage.ENGLISH -> AppLanguage.VIETNAMESE
                AppLanguage.VIETNAMESE -> AppLanguage.JAPANESE
            }
            settingRepository.changeLanguage(newLang)
        }

    fun onChangeThemeClick() =
        execute {
            val currentTheme = settingRepository.appTheme.value
            val newTheme = when (currentTheme) {
                AppTheme.LIGHT -> AppTheme.DARK
                AppTheme.DARK -> AppTheme.LIGHT
            }
            settingRepository.changeTheme(newTheme)
        }

    fun setAnalyticsConsent(allowed: Boolean) = updateConsent { copy(analytics = allowed) }

    fun setCrashReportConsent(allowed: Boolean) = updateConsent { copy(crashReports = allowed) }

    // Each change reads the stored choice and writes the result under one lock: two quick
    // taps must not both start from the same old value and undo each other.
    private val consentLock = kotlinx.coroutines.sync.Mutex()

    private fun updateConsent(change: ConsentChoices.() -> ConsentChoices) =
        launchEffect {
            // A switch in Settings is an answer too: the first-run prompt is not shown again.
            consentLock.withLock {
                privacyConsent.update(
                    privacyConsent.choices.value
                        .change()
                        .copy(decided = true)
                )
            }
        }
}
