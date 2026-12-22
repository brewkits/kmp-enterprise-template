package com.kmp.base.core.common.mvi

import com.kmp.base.core.error.model.ApiError
import com.kmp.base.core.error.model.ErrorAction
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class GlobalActionPerformerTest {
    private val calls = mutableListOf<String>()

    private fun error(
        action: ErrorAction,
        data: String? = null
    ) = ApiError(messageKey = "m", action = action, actionData = data)

    @Test
    fun `each error action reaches its handler and only web links are opened`() =
        runTest(UnconfinedTestDispatcher()) {
            val performer = GlobalActionPerformer(
                scope = backgroundScope,
                onLogout = { calls += "logout" },
                onOpenWeb = { calls += "web:$it" },
                onDeepLink = { calls += "link:$it" }
            )

            performer.performAction(error(ErrorAction.LOGOUT))
            performer.performAction(error(ErrorAction.OPEN_WEB, "https://a.test"))
            performer.performAction(error(ErrorAction.UPDATE, "http://b.test"))
            performer.performAction(error(ErrorAction.OPEN_WEB, "file:///etc/passwd"))
            performer.performAction(error(ErrorAction.UPDATE, "javascript://x"))
            performer.performAction(error(ErrorAction.OPEN_WEB))
            performer.performAction(error(ErrorAction.DEEP_LINK, "kmpbase://home"))
            performer.performAction(error(ErrorAction.RETRY))
            performer.performAction(error(ErrorAction.NONE))

            // http is blocked: a server-sent link must be https (DeepLinkRouter.isSafeWebUrl).
            assertEquals(listOf("logout", "web:https://a.test", "link:kmpbase://home"), calls)
        }
}
