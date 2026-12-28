package com.kmp.base.ui.privacy

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kmp.base.core.common.privacy.ConsentChoices
import com.kmp.base.core.common.privacy.InMemoryPrivacyConsent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ConsentPromptTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun allowingTurnsBothOnAndTheQuestionGoesAway() {
        val consent = InMemoryPrivacyConsent()
        compose.setContent { ConsentPrompt(consent) }

        compose.onNodeWithText("Allow").performClick()
        compose.waitUntil(5_000) { consent.choices.value.decided }

        assertEquals(ConsentChoices(analytics = true, crashReports = true, decided = true), consent.choices.value)
        compose.onNodeWithText("Allow").assertDoesNotExist()
    }

    @Test
    fun decliningIsOneTapAndSharesNothing() {
        val consent = InMemoryPrivacyConsent()
        compose.setContent { ConsentPrompt(consent) }

        compose.onNodeWithText("No thanks").performClick()
        compose.waitUntil(5_000) { consent.choices.value.decided }

        assertEquals(ConsentChoices(analytics = false, crashReports = false, decided = true), consent.choices.value)
    }

    @Test
    fun anAnsweredQuestionIsNotAskedAgain() {
        val consent = InMemoryPrivacyConsent(ConsentChoices(decided = true))
        compose.setContent { ConsentPrompt(consent) }

        compose.onNodeWithText("No thanks").assertDoesNotExist()
    }
}
