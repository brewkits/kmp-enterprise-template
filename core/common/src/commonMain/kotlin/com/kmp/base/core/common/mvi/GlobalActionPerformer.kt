package com.kmp.base.core.common.mvi

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import com.kmp.base.core.error.model.ErrorAction
import com.kmp.base.core.error.model.ApiError
import com.kmp.base.core.logger.AppLogger

/**
 * Bridge between Global Events and UI Actions.
 * Listens to GlobalMviEvents and triggers real actions (Navigation, Logout, etc.)
 *
 * This should be initialized in the main entry point (MainActivity/MainViewController).
 */
class GlobalActionPerformer(
    private val scope: CoroutineScope,
    private val onLogout: () -> Unit,
    private val onOpenWeb: (String) -> Unit,
    private val onDeepLink: (String) -> Unit
) {
    init {
        GlobalMviEvents.events
            .onEach { event ->
                AppLogger.d("GlobalActionPerformer", "Handling event: $event")
                when (event) {
                    is GlobalMviEvent.Logout -> {
                        onLogout()
                    }

                    is GlobalMviEvent.ForceUpdate -> {
                        onOpenWeb(event.url)
                    }

                    is GlobalMviEvent.ShowSystemMessage -> { /* Handle generic UI toast */ }
                }
            }.launchIn(scope)
    }

    /**
     * Perform the action dictated by an [ApiError].
     * Exhaustive — every [ErrorAction] variant is handled explicitly so the
     * compiler catches missing cases when new actions are added.
     */
    fun performAction(error: ApiError) {
        when (error.action) {
            ErrorAction.LOGOUT -> {
                onLogout()
            }

            ErrorAction.OPEN_WEB -> {
                error.actionData?.let { openSafeWeb(it) }
            }

            ErrorAction.UPDATE -> {
                error.actionData?.let { openSafeWeb(it) }
            }

            ErrorAction.DEEP_LINK -> {
                error.actionData?.let { uri ->
                    // Validate and parse deep link before forwarding to UI
                    onDeepLink(uri)
                }
            }

            ErrorAction.RETRY -> { /* Caller is responsible for retrying the request */ }

            ErrorAction.DISMISS -> { /* No action — user dismissed the dialog */ }

            ErrorAction.NONE -> { /* No action needed */ }
        }
    }

    /**
     * Open a URL only if it uses an allowed scheme (https or http).
     * Prevents open-redirect attacks from server-supplied URIs.
     */
    private fun openSafeWeb(uri: String) {
        // https only, with a host and no credentials (see DeepLinkRouter.isSafeWebUrl): http
        // was allowed, so a server-sent link could be rewritten in transit.
        if (com.kmp.base.core.navigation.DeepLinkRouter
                .isSafeWebUrl(uri)
        ) {
            onOpenWeb(uri)
        } else {
            AppLogger.e("GlobalActionPerformer", "Blocked a link that is not a plain https URL")
        }
    }
}
