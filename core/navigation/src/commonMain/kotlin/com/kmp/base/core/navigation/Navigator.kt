package com.kmp.base.core.navigation

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/**
 * Enterprise Navigation Router for Super Apps.
 * Modern Type-Safe Navigation using kotlinx.serialization.
 *
 * Design: Command Bus pattern.
 * - [Navigator] emits [NavigationCommand] events.
 * - [NavigationBus] is the observable stream consumed by the UI layer.
 * - The UI layer (composeApp) executes commands using the actual nav library.
 * - Feature modules only depend on [Navigator] — zero coupling to Jetpack/Voyager/Decompose.
 */
interface Navigator {
    /**
     * Navigate to a [NavRoute]. Use @Serializable objects for type-safety.
     * Will be intercepted by GuardedNavigator before execution.
     */
    fun navigateTo(route: Any)

    /** Pop the current screen off the back stack. */
    // Navigates to the route and removes every other destination from the back stack.
    fun navigateAndClear(route: Any)

    fun back()

    /** Clear the entire back stack and return to the root destination. */
    fun popToRoot()
}

/**
 * Marker for a route reachable without an authenticated session (e.g. Login, Onboarding,
 * ForgotPassword, OTP). A feature's own route type implements this to be recognized by
 * GuardedNavigator, instead of composeApp having to import and whitelist every feature route.
 */
interface PublicRoute

/**
 * The observable command stream consumed by the UI execution layer (e.g. [NavigationEventHandler]).
 * Separate interface allows the UI to collect commands without being able to emit them.
 */
interface NavigationBus {
    val commands: Flow<NavigationCommand>
}

/**
 * Sealed hierarchy of all navigation commands.
 * Adding a new command = adding a new subclass here + handling in NavigationEventHandler.
 */
sealed class NavigationCommand {
    /**
     * Navigate forward to [route]. If [clearBackStack] is true, all previous destinations
     * are removed (e.g. after Login).
     */
    data class Push(
        val route: Any,
        val clearBackStack: Boolean = false
    ) : NavigationCommand()

    /** Pop the top destination. */
    data object Pop : NavigationCommand()

    /** Clear entire back stack and go to the root destination. */
    data object PopToRoot : NavigationCommand()
}

/**
 * Shell NavRoutes known to the app host (:composeApp).
 * Feature-specific routes are defined in each feature's :api module.
 *
 * Rule: Only add a route here if it is navigated to from OUTSIDE a feature
 * (e.g. deep links, global logout) or if it is the root of the app graph.
 */
sealed interface NavRoute {
    @Serializable
    data object Login : NavRoute, PublicRoute

    @Serializable
    data class Home(
        val tab: String? = null
    ) : NavRoute

    @Serializable
    data object DebugFeatures : NavRoute

    @Serializable
    data object SynergyDemo : NavRoute
}
