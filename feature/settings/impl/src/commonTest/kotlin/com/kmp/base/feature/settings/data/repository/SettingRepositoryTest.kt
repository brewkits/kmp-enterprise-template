package com.kmp.base.feature.settings.data.repository

import com.kmp.base.core.storage.LocalStorage
import com.kmp.base.feature.settings.data.model.AppLanguage
import com.kmp.base.feature.settings.data.model.AppTheme
import com.kmp.base.core.common.util.LanguageManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class SettingRepositoryTest {
    private val testDispatcher = StandardTestDispatcher()
    private val testScope = TestScope(testDispatcher)

    private class FakeLocalStorage : LocalStorage {
        val data = mutableMapOf<String, String>()

        override suspend fun saveString(
            key: String,
            value: String
        ) {
            data[key] = value
        }

        override suspend fun getString(key: String): String? = data[key]

        override suspend fun saveInt(
            key: String,
            value: Int
        ) {
            data[key] = value.toString()
        }

        override suspend fun getInt(key: String): Int? = data[key]?.toIntOrNull()

        override suspend fun saveBoolean(
            key: String,
            value: Boolean
        ) {
            data[key] = value.toString()
        }

        override suspend fun getBoolean(key: String): Boolean? = data[key]?.toBooleanStrictOrNull()

        override suspend fun saveLong(
            key: String,
            value: Long
        ) {
            data[key] = value.toString()
        }

        override suspend fun getLong(key: String): Long? = data[key]?.toLongOrNull()

        override suspend fun remove(key: String) {
            data.remove(key)
        }

        override suspend fun clear() {
            data.clear()
        }

        override suspend fun exists(key: String): Boolean = data.containsKey(key)
    }

    private class FakeLanguageManager : LanguageManager {
        var lang = "en"

        override fun getCurrentLanguage(): String = lang

        override fun setLanguage(languageCode: String) {
            lang = languageCode
        }
    }

    @Test
    fun `initial theme is null before any setting`() =
        runTest(testDispatcher) {
            val storage = FakeLocalStorage()
            val languageManager = FakeLanguageManager()
            val repo = SettingRepositoryImpl(storage, languageManager, testScope)
            assertNull(repo.getTheme())
        }

    @Test
    fun `changeTheme persists and reflects in getTheme`() =
        runTest(testDispatcher) {
            val storage = FakeLocalStorage()
            val languageManager = FakeLanguageManager()
            val repo = SettingRepositoryImpl(storage, languageManager, testScope)

            repo.changeTheme(AppTheme.DARK)
            assertEquals(AppTheme.DARK, repo.getTheme())
        }

    @Test
    fun `changeLanguage persists and reflects in getLanguage`() =
        runTest(testDispatcher) {
            val storage = FakeLocalStorage()
            val languageManager = FakeLanguageManager()
            val repo = SettingRepositoryImpl(storage, languageManager, testScope)

            repo.changeLanguage(AppLanguage.VIETNAMESE)
            assertEquals(AppLanguage.VIETNAMESE, repo.getLanguage())
            assertEquals("vi", languageManager.getCurrentLanguage())
        }

    @Test
    fun `appTheme flow emits LIGHT by default`() =
        runTest(testDispatcher) {
            val repo = SettingRepositoryImpl(FakeLocalStorage(), FakeLanguageManager(), testScope)
            assertEquals(AppTheme.LIGHT, repo.appTheme.first())
        }

    @Test
    fun `appLanguage flow emits ENGLISH by default`() =
        runTest(testDispatcher) {
            val repo = SettingRepositoryImpl(FakeLocalStorage(), FakeLanguageManager(), testScope)
            // English is the app's default language (the default resource set is English).
            assertEquals(AppLanguage.ENGLISH, repo.appLanguage.first())
        }

    @Test
    fun `theme toggle round-trips correctly`() =
        runTest(testDispatcher) {
            val repo = SettingRepositoryImpl(FakeLocalStorage(), FakeLanguageManager(), testScope)

            repo.changeTheme(AppTheme.DARK)
            assertEquals(AppTheme.DARK, repo.getTheme())

            repo.changeTheme(AppTheme.LIGHT)
            assertEquals(AppTheme.LIGHT, repo.getTheme())
        }

    @Test
    fun `all app languages are storable`() =
        runTest(testDispatcher) {
            val repo = SettingRepositoryImpl(FakeLocalStorage(), FakeLanguageManager(), testScope)

            for (lang in AppLanguage.values()) {
                repo.changeLanguage(lang)
                assertEquals(lang, repo.getLanguage())
            }
        }

    // Pushing a language at start-up recreates the Android activity, so only a choice is pushed.
    @Test
    fun `start-up leaves the platform language alone until the user has chosen one`() =
        runTest(testDispatcher) {
            val untouched = FakeLanguageManager().apply { lang = "fr" }
            SettingRepositoryImpl(FakeLocalStorage(), untouched, backgroundScope)
            testScheduler.runCurrent()
            assertEquals("fr", untouched.lang)

            val storage = FakeLocalStorage()
            val first = SettingRepositoryImpl(storage, FakeLanguageManager(), backgroundScope)
            first.changeLanguage(AppLanguage.VIETNAMESE)
            val restarted = FakeLanguageManager()
            SettingRepositoryImpl(storage, restarted, backgroundScope)
            testScheduler.runCurrent()
            assertEquals("vi", restarted.lang)
        }
}
