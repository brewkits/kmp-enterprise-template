package com.kmp.base.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavHostController
import com.kmp.base.core.navigation.NavigationBus
import com.kmp.base.core.navigation.NavigationCommand
import com.kmp.base.core.navigation.NavRoute
import org.koin.compose.koinInject

/**
 * UI-layer execution engine for navigation commands.
 *
 * This is THE ONLY file that depends on [NavHostController] (Jetpack Navigation).
 *
 * To swap to Voyager or Decompose:
 * 1. Replace the body of [NavigationEventHandler] with the equivalent Voyager/Decompose calls.
 * 2. Everything else in the project (ViewModels, Feature modules) stays untouched.
 *
 * Called once at the root of the Compose tree in App.kt:
 *   NavigationEventHandler(navController = rememberNavController())
 */
@Composable
fun NavigationEventHandler(
    navController: NavHostController,
    bus: NavigationBus = koinInject(),
) {
    LaunchedEffect(navController) {
        bus.commands.collect { command ->
            when (command) {
                is NavigationCommand.Push -> {
                    if (command.clearBackStack) {
                        navController.navigate(command.route) {
                            popUpTo(0) { inclusive = true }
                        }
                    } else {
                        navController.navigate(command.route) {
                            launchSingleTop = true
                        }
                    }
                }

                NavigationCommand.Pop -> {
                    navController.popBackStack()
                }

                NavigationCommand.PopToRoot -> {
                    navController.popBackStack(
                        route = NavRoute.Home(),
                        inclusive = false,
                    )
                }
            }
        }
    }
}
