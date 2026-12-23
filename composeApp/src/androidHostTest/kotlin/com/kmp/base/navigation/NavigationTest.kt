package com.kmp.base.navigation

import com.kmp.base.core.common.util.SessionManager
import com.kmp.base.core.navigation.NavRoute
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Before
import org.junit.Test

class NavigationTest {
    private val mockDelegate = mockk<GlobalNavigator>(relaxed = true)
    private val mockSessionManager = mockk<SessionManager>()
    private lateinit var navigator: GuardedNavigator

    @Before
    fun setup() {
        navigator = GuardedNavigator(mockDelegate, mockSessionManager)
    }

    @Test
    fun `navigation - allows Home if user is logged in`() {
        every { mockSessionManager.isLoggedIn } returns true

        navigator.navigateTo(NavRoute.Home())

        verify { mockDelegate.navigateTo(NavRoute.Home()) }
    }

    @Test
    fun `navigation - redirects to Login if session is dead and targeting Home`() {
        every { mockSessionManager.isLoggedIn } returns false

        navigator.navigateTo(NavRoute.Home())

        // Should ignore Home and force Login with clearing backstack
        verify { mockDelegate.navigateAndClear(NavRoute.Login) }
    }

    @Test
    fun `navigation - allows Login always`() {
        every { mockSessionManager.isLoggedIn } returns false

        navigator.navigateTo(NavRoute.Login)

        verify { mockDelegate.navigateTo(NavRoute.Login) }
    }
}
