package com.kmp.base.push

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.kmp.base.core.common.privacy.PrivacyConsent
import com.kmp.base.core.common.util.SessionManager
import com.kmp.base.core.storage.SecureStorage
import com.kmp.base.platform.NotificationPermissionEffect
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * Registers this device for push notifications once someone is signed in.
 *
 * [route] is the current screen. Signing in changes nothing else this can observe, so it has to be
 * the route itself: "is there a screen" stays true from the login screen on, Compose then skips
 * this function, and nobody was asked until the app was restarted.
 */
@Composable
internal fun PushSetup(
    route: String?,
    isLocked: Boolean,
    sessionManager: SessionManager
) {
    val pushRegistrar: PushRegistrar = koinInject()
    // Not while locked: the question would open on top of the lock screen.
    if (isLocked || route == null || !sessionManager.isLoggedIn) return
    // One question at a time: the privacy prompt comes first.
    val consent by koinInject<PrivacyConsent>().choices.collectAsState()
    if (!consent.decided) return
    val storage: SecureStorage = koinInject()
    val ask = remember(storage) { NotificationAsk(storage) }
    val scope = rememberCoroutineScope()
    val mayAsk by produceState<Boolean?>(null) { value = ask.mayAsk() }
    mayAsk?.let { allowed ->
        NotificationPermissionEffect(
            mayAsk = allowed,
            rationale = { answer ->
                NotificationRationale { accepted ->
                    scope.launch { ask.answered(accepted) }
                    answer(accepted)
                }
            },
            onResult = { pushRegistrar.register() },
        )
    }
}
