package com.kmp.base.navigation

import com.kmp.base.core.common.util.Relay
import com.kmp.base.core.navigation.NavigationBus
import com.kmp.base.core.navigation.NavigationCommand
import com.kmp.base.core.navigation.Navigator
import kotlinx.coroutines.flow.Flow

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
class GlobalNavigator : Navigator, NavigationBus {
    // KRelay: thread-safe MutableSharedFlow wrapper, buffer 64, multi-cast capable.
    private val _relay = Relay<NavigationCommand>()

    override val commands: Flow<NavigationCommand> = _relay.events

    override fun navigateTo(route: Any) {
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
    fun navigateAndClear(route: Any) {
        _relay.dispatch(NavigationCommand.Push(route, clearBackStack = true))
    }
}
