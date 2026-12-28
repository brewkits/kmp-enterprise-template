package com.kmp.base.ui.privacy

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import com.kmp.base.core.common.privacy.ConsentChoices
import com.kmp.base.core.common.privacy.PrivacyConsent
import com.kmp.base.core.ui.Res
import com.kmp.base.core.ui.consent_allow
import com.kmp.base.core.ui.consent_body
import com.kmp.base.core.ui.consent_decline
import com.kmp.base.core.ui.consent_title
import com.kmp.base.core.ui.theme.AppTheme
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * Asks once, the first time a signed-in user reaches Home, whether analytics and crash reports
 * may be sent. Declining is one tap, like allowing; dismissing without an answer asks again
 * next time. Nothing is sent before an answer, since every collector is off by default.
 */
@Composable
fun ConsentPrompt(consent: PrivacyConsent) {
    val loaded by consent.loaded.collectAsState()
    val choices by consent.choices.collectAsState()
    if (!loaded || choices.decided) return
    val scope = rememberCoroutineScope()

    fun answer(allow: Boolean) {
        scope.launch { consent.update(ConsentChoices(analytics = allow, crashReports = allow, decided = true)) }
    }
    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(Res.string.consent_title, AppTheme.brand.name)) },
        text = { Text(stringResource(Res.string.consent_body)) },
        confirmButton = {
            TextButton(onClick = { answer(true) }) { Text(stringResource(Res.string.consent_allow)) }
        },
        dismissButton = {
            TextButton(onClick = { answer(false) }) { Text(stringResource(Res.string.consent_decline)) }
        },
    )
}
