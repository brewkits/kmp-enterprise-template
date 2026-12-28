package com.kmp.base.push

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import com.kmp.base.core.common.privacy.ConsentChoices
import com.kmp.base.core.common.privacy.PrivacyConsent
import com.kmp.base.core.common.util.SessionManager
import com.kmp.base.core.storage.SecureStorage
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class PushSetupTest {
    @get:Rule
    val compose = createComposeRule()

    private var signedIn = false
    private var route by mutableStateOf<String?>("login")
    private val consent = MutableStateFlow(ConsentChoices(decided = true))
    private val registrar = mockk<PushRegistrar>(relaxed = true)
    private val session = mockk<SessionManager> { every { isLoggedIn } answers { signedIn } }

    @Before
    fun setUp() {
        stopKoin()
        startKoin {
            modules(
                module {
                    single { registrar }
                    single<PrivacyConsent> { mockk { every { choices } returns consent } }
                    single<SecureStorage> {
                        mockk {
                            coEvery { getLong(any()) } returns null
                            coEvery { getBoolean(any()) } returns null
                        }
                    }
                }
            )
        }
    }

    @After
    fun tearDown() = stopKoin()

    private fun questions(): Int {
        compose.waitForIdle()
        return compose.onAllNodesWithText("Not now").fetchSemanticsNodes().size
    }

    @Test
    fun `signing in is enough to be asked, without restarting the app`() {
        compose.setContent { PushSetup(route = route, isLocked = false, sessionManager = session) }
        check(questions() == 0) { "asked while signed out" }

        signedIn = true
        route = "home"

        compose.waitUntil(timeoutMillis = 10_000) { questions() == 1 }
        verify(exactly = 0) { registrar.register() }
    }

    @Test
    fun `the privacy question comes first`() {
        signedIn = true
        consent.value = ConsentChoices(decided = false)
        compose.setContent { PushSetup(route = "home", isLocked = false, sessionManager = session) }
        check(questions() == 0) { "two questions at once" }

        consent.value = ConsentChoices(decided = true)
        compose.waitUntil(timeoutMillis = 10_000) { questions() == 1 }
    }
}
