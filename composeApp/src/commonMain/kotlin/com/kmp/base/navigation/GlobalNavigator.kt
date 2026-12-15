package com.kmp.base.navigation

import com.kmp.base.core.common.util.Relay
import com.kmp.base.core.navigation.NavigationBus
import com.kmp.base.core.navigation.NavigationCommand
import com.kmp.base.core.navigation.Navigator
import kotlinx.coroutines.flow.Flow

import com.kmp.base.core.common.analytics.AnalyticsTracker

/**
 * Singleton implementation of [Navigator] and [NavigationBus] using [Relay] (KRelay).
 *
 * Design:
 * - [Navigator] side: Any class (ViewModel, UseCase, etc.) injected with [Navigator] can emit commands.
 * - [NavigationBus] side: The UI layer collects [commands] and executes them via the actual nav library.
 *
 * Swap library later: Only replace [NavigationEventHandler] in App.kt.
 * This class never changes when swapping Jetpack → Voyager → Decompose.
 *
 * Registered in Koin as:
 *   val instance = GlobalNavigator()
 *   single<Navigator> { instance }
 *   single<NavigationBus> { instance }
 */
class GlobalNavigator(
    private val analyticsTracker: AnalyticsTracker
) : Navigator,
    NavigationBus {
    // KRelay: thread-safe MutableSharedFlow wrapper, buffer 64, multi-cast capable.
    // queueWhileInactive: a command issued while the NavHost is not collecting (Activity
    // recreation, app start) is delivered when it resumes instead of being dropped, which left
    // e.g. a successful login stuck on the login screen. NavigationEventHandler is the only
    // collector.
    private val _relay = Relay<NavigationCommand>(queueWhileInactive = true)

    override val commands: Flow<NavigationCommand> = _relay.events

    override fun navigateTo(route: Any) {
        val screenName = route::class.simpleName ?: route.toString()
        analyticsTracker.logEvent("screen_view", mapOf("screen_name" to screenName))
        _relay.dispatch(NavigationCommand.Push(route))
    }

    override fun back() {
        _relay.dispatch(NavigationCommand.Pop)
    }

    override fun popToRoot() {
        _relay.dispatch(NavigationCommand.PopToRoot)
    }

    /**
     * Convenience for logout / forced re-login flows:
     * Navigate to [route] AND clear the entire back stack.
     */
    override fun navigateAndClear(route: Any) {
        _relay.dispatch(NavigationCommand.Push(route, clearBackStack = true))
    }
}
