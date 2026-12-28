package com.kmp.base.feature.settings.presentation

import com.kmp.base.core.logger.catching
import com.kmp.base.core.logger.AppLogger
import androidx.compose.runtime.Immutable
import com.kmp.base.core.common.mvi.BaseMviViewModel
import com.kmp.base.core.common.privacy.ConsentChoices
import com.kmp.base.core.common.privacy.PrivacyConsent
import kotlinx.coroutines.sync.withLock
import com.kmp.base.core.common.sync.PendingUserWork
import com.kmp.base.core.common.mvi.ExtendedMviScope
import com.kmp.base.core.common.util.AccountRemoval
import com.kmp.base.core.common.util.AccountRemover
import com.kmp.base.core.common.util.SessionManager
import com.kmp.base.core.storage.AesCrypto
import com.kmp.base.feature.settings.data.model.AppLanguage
import com.kmp.base.feature.settings.data.model.AppTheme
import com.kmp.base.feature.settings.data.repository.SettingRepository

private const val SHOWN_CIPHER_CHARS = 10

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
    /** Unsent transfers a sign-out would cancel: set while the user is asked to confirm it. */
    val logoutWouldLose: Int? = null,
    /** Set while the user is asked to confirm deleting the account: the unsent transfers it drops. */
    val deletionWouldLose: Int? = null,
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
// One public function per setting and per step of signing out, as MVI asks.
@Suppress("TooManyFunctions", "LongParameterList")
class SettingViewModel(
    private val sessionManager: SessionManager,
    private val settingRepository: SettingRepository,
    private val aesCrypto: AesCrypto,
    private val privacyConsent: PrivacyConsent,
    private val pendingWork: PendingUserWork? = null,
    private val accountRemover: AccountRemover = AccountRemover { AccountRemoval.FAILED },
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
            catching { aesCrypto.encrypt(state.secureMemo) }
                .onSuccess {
                    val start = it.take(SHOWN_CIPHER_CHARS)
                    postSideEffect(SettingSideEffect.ShowToast("Encrypted with AES-256: $start..."))
                    reduce { copy(isMemoVisible = false, decryptedMemo = "") }
                }.onFailure {
                    postSideEffect(SettingSideEffect.ShowError("Encryption failed"))
                }
        }

    fun decryptAndShowMemo() =
        execute {
            catching { aesCrypto.decrypt(aesCrypto.encrypt(state.secureMemo)) }
                .onSuccess {
                    reduce { copy(decryptedMemo = it, isMemoVisible = true) }
                }.onFailure {
                    postSideEffect(SettingSideEffect.ShowError("Decryption failed: Secure key might be invalid"))
                }
        }

    fun hideMemo() =
        execute {
            reduce { copy(isMemoVisible = false, decryptedMemo = "") }
        }

    /** Signs out, after asking first if that would throw away something not sent yet. */
    fun requestLogout() =
        execute {
            launchEffect(onFailure = { logout() }) {
                val waiting = pendingWork?.count() ?: 0
                if (waiting > 0) execute { reduce { copy(logoutWouldLose = waiting) } } else logout()
            }
        }

    fun cancelLogout() = execute { reduce { copy(logoutWouldLose = null) } }

    fun logout() =
        execute {
            reduce { copy(isLoading = true, logoutWouldLose = null) }
            // Wipes the database and tokens, so it must not hold the intent queue.
            launchEffect {
                try {
                    catching { sessionManager.logout() }
                        .onSuccess {
                            execute { postSideEffect(SettingSideEffect.LogoutSuccess) }
                        }.onFailure {
                            // A message key, resolved to localised text by the UI; never e.message, which is
                            // internal detail and not translated.
                            AppLogger.e("SettingViewModel", "Logout failed", it)
                            execute { postSideEffect(SettingSideEffect.ShowError("error_generic")) }
                        }
                } finally {
                    execute { reduce { copy(isLoading = false) } }
                }
            }
        }

    /** Always asks first: it cannot be undone. */
    fun requestAccountDeletion() =
        execute {
            launchEffect {
                val waiting = pendingWork?.count() ?: 0
                execute { reduce { copy(deletionWouldLose = waiting) } }
            }
        }

    fun cancelAccountDeletion() = execute { reduce { copy(deletionWouldLose = null) } }

    fun deleteAccount() =
        execute {
            if (state.isLoading) return@execute
            reduce { copy(isLoading = true, deletionWouldLose = null) }
            launchEffect(onFailure = { finishDeletion(AccountRemoval.FAILED) }) {
                val outcome = accountRemover.deleteAccount()
                execute { finishDeletion(outcome) }
            }
        }

    private suspend fun ExtendedMviScope<SettingState, SettingSideEffect>.finishDeletion(outcome: AccountRemoval) {
        reduce { copy(isLoading = false) }
        when (outcome) {
            // Signing out has already taken the user to the login screen.
            AccountRemoval.DELETED -> postSideEffect(SettingSideEffect.LogoutSuccess)

            AccountRemoval.DECLINED -> Unit

            AccountRemoval.NOT_EMPTY -> postSideEffect(SettingSideEffect.ShowError("error_account_not_empty"))

            AccountRemoval.FAILED -> postSideEffect(SettingSideEffect.ShowError("error_account_delete_failed"))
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
