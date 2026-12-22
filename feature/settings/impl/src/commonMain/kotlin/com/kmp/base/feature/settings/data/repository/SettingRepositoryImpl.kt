package com.kmp.base.feature.settings.data.repository

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.plus
import com.kmp.base.core.storage.LocalStorage
import com.kmp.base.feature.settings.data.local.getLanguage
import com.kmp.base.feature.settings.data.local.getTheme
import com.kmp.base.feature.settings.data.local.setLanguage
import com.kmp.base.feature.settings.data.local.setTheme
import com.kmp.base.feature.settings.data.model.AppLanguage
import com.kmp.base.feature.settings.data.model.AppTheme
import com.kmp.base.core.common.platform.getSystemLanguage
import com.kmp.base.core.common.platform.isSystemInDarkTheme
import com.kmp.base.core.common.repository.BaseRepository
import com.kmp.base.core.common.util.LanguageManager

class SettingRepositoryImpl(
    private val localStorage: LocalStorage,
    private val languageManager: LanguageManager,
    private val appScope: CoroutineScope
) : BaseRepository(),
    SettingRepository {
    private val repositoryScope = appScope + SupervisorJob(appScope.coroutineContext[Job])

    private var initJob: Job? = null

    // English until the saved or system language is loaded, matching the default resources.
    private val _appLanguage = MutableStateFlow(AppLanguage.ENGLISH)
    override val appLanguage: StateFlow<AppLanguage> = _appLanguage.asStateFlow()

    private val _appTheme = MutableStateFlow(AppTheme.LIGHT)
    override val appTheme: StateFlow<AppTheme> = _appTheme.asStateFlow()

    init {
        initJob = repositoryScope.launch {
            try {
                val savedLang = getLanguage()
                val targetLang = if (savedLang != null) {
                    savedLang
                } else {
                    AppLanguage.fromCode(getSystemLanguage())
                }
                _appLanguage.value = targetLang
                // Only a language the user chose is pushed to the platform. Setting the system's own
                // language changes nothing on screen, yet made Android recreate the activity on
                // every first launch.
                if (savedLang != null) languageManager.setLanguage(savedLang.code)

                val savedTheme = getTheme()
                _appTheme.value = savedTheme ?: if (isSystemInDarkTheme()) AppTheme.DARK else AppTheme.LIGHT
            } catch (_: Exception) {
                // Keep default values if loading fails
            }
        }
    }

    override suspend fun changeLanguage(newLang: AppLanguage) {
        try {
            localStorage.setLanguage(newLang.name)
            languageManager.setLanguage(newLang.code)
            _appLanguage.value = newLang
        } catch (_: Exception) {
            // Don't update state on storage failure to avoid inconsistency
        }
    }

    override suspend fun getLanguage(): AppLanguage? =
        try {
            val langCode = localStorage.getLanguage()
            // FIX: AppLanguage.valueOf() throws IllegalArgumentException if the stored name
            // no longer exists (e.g. an enum member was renamed between releases). The stored
            // value from a previous install would crash the app on every launch.
            // fromName() returns null for unknown names so the caller can fall back safely.
            langCode?.let { AppLanguage.fromName(it) }
        } catch (_: Exception) {
            null
        }

    override suspend fun changeTheme(newTheme: AppTheme) {
        try {
            localStorage.setTheme(newTheme.name)
            _appTheme.value = newTheme
        } catch (_: Exception) {
            // Don't update state on storage failure
        }
    }

    override suspend fun getTheme(): AppTheme? =
        try {
            val themeCode = localStorage.getTheme()
            // Same valueOf → fromName fix as getLanguage().
            themeCode?.let { AppTheme.fromName(it) }
        } catch (_: Exception) {
            null
        }

    fun clear() {
        initJob?.cancel()
    }
}
