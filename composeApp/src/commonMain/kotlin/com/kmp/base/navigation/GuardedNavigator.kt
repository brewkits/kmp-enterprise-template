package com.kmp.base.navigation

import com.kmp.base.core.common.util.SessionManager
import com.kmp.base.core.logger.AppLogger
import com.kmp.base.core.navigation.NavRoute
import com.kmp.base.core.navigation.Navigator

/**
 * Security Guard wrapper around [Navigator].
 *
 * Intercepts every navigation command before it reaches [GlobalNavigator]:
 * - Public routes (e.g. [NavRoute.Login]) are always allowed.
 * - Protected routes are blocked and redirected to [NavRoute.Login] if the user
 *   is not authenticated.
 *
 * To add a new public route: add it to [isPublicRoute].
 * To add a new protected route: do nothing — it is blocked by default.
 *
 * Koin registration:
 *   single<Navigator> { GuardedNavigator(get<GlobalNavigator>(), get()) }
 */
class GuardedNavigator(
    private val delegate: GlobalNavigator,
    private val sessionManager: SessionManager,
) : Navigator {
    override fun navigateTo(route: Any) {
        if (isPublicRoute(route) || sessionManager.isLoggedIn) {
            delegate.navigateTo(route)
        } else {
            AppLogger.w(
                "GuardedNavigator",
                "🚫 Navigation to $route blocked — user not authenticated. Redirecting to Login."
            )
            delegate.navigateAndClear(NavRoute.Login)
        }
    }

    override fun back() = delegate.back()

    override fun popToRoot() = delegate.popToRoot()

    /**
     * Routes that do NOT require authentication.
     * Extend this list if you add a new public screen (e.g. Onboarding, ForgotPassword).
     */
    private fun isPublicRoute(route: Any): Boolean =
        when (route) {
            is NavRoute.Login -> true
            else -> false
        }
}
