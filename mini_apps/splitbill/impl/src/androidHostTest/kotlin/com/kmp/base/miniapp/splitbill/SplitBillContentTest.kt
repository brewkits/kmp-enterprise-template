package com.kmp.base.miniapp.splitbill

import com.kmp.base.core.common.money.Currency
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SplitBillContentTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun splitsWithTipToTheCent() {
        compose.setContent { SplitBillContent(currency = Currency("USD")) }

        compose.onNodeWithTag("bill").performTextInput("100")
        compose.onNodeWithText("+").performClick()

        compose.onNodeWithText("3 people").assertExists()
        compose.onNodeWithText("$36.66").assertExists()
        compose.onNodeWithText("Total with tip: $110.00").assertExists()
        compose.onNodeWithText("2 of you pay $0.01 more, so it adds up exactly.").assertExists()
    }

    @Test
    fun noTipAndAnEvenSplitNeedsNoExtraCents() {
        compose.setContent { SplitBillContent(currency = Currency("USD")) }

        compose.onNodeWithText("0%").performClick()
        compose.onNodeWithTag("bill").performTextInput("50")

        compose.onNodeWithText("$25.00").assertExists()
        compose
            .onAllNodes(
                androidx.compose.ui.test
                    .hasText("cent more", substring = true)
            ).fetchSemanticsNodes()
            .let {
                assert(it.isEmpty())
            }
    }
}
