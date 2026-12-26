package com.kmp.base.feature.settings.presentation

import com.kmp.base.core.ui.settings_privacy_note
import com.kmp.base.core.ui.settings_send_crash_reports
import com.kmp.base.core.ui.settings_share_analytics
import com.kmp.base.core.ui.settings_privacy_section
import androidx.compose.ui.platform.testTag
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Insights
import com.kmp.base.core.common.privacy.ConsentChoices
import com.kmp.base.core.ui.settings_app_section
import com.kmp.base.core.ui.settings_language
import com.kmp.base.core.ui.settings_dark_mode
import com.kmp.base.core.ui.settings_security
import com.kmp.base.core.ui.settings_secure_memo
import com.kmp.base.core.ui.settings_no_memo
import com.kmp.base.core.ui.settings_account
import com.kmp.base.core.ui.settings_about
import com.kmp.base.core.ui.settings_licenses
import com.kmp.base.core.ui.action_show
import com.kmp.base.core.ui.action_hide
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.DarkMode
import com.kmp.base.core.network.AppFlavor
import com.kmp.base.core.network.Environment
import org.koin.compose.koinInject
import com.kmp.base.core.ui.action_logout
import com.kmp.base.core.ui.mvi.collectAsEffect
import com.kmp.base.core.ui.mvi.CollectUiActions
import com.kmp.base.core.ui.mvi.LocalUiActionHandler
import com.kmp.base.core.common.mvi.UiAction
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kmp.base.core.ui.theme.AppTheme
import com.kmp.base.feature.settings.data.model.AppTheme as SettingsAppTheme
import com.kmp.base.feature.settings.data.model.AppLanguage
import com.kmp.base.core.ui.Res
import com.kmp.base.core.ui.bottom_item_setting
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

import com.kmp.base.core.common.model.AppUiType
import com.kmp.base.core.ui.components.NativeFeaturePlaceholder

import com.kmp.base.core.common.model.LocalAppUiType

@Composable
fun SettingPage(viewModel: SettingViewModel = koinViewModel()) {
    val uiType = LocalAppUiType.current
    if (uiType == AppUiType.NATIVE) {
        NativeFeaturePlaceholder(
            featureName = "Settings & Security",
            uiType = uiType
        )
        return
    }

    val handleUiAction = LocalUiActionHandler.current
    CollectUiActions(viewModel)
    val flavor = koinInject<Environment>().flavor
    val showDemoSections = flavor == AppFlavor.DEMO || flavor == AppFlavor.DEV
    viewModel.sideEffect.collectAsEffect { effect ->
        when (effect) {
            is SettingSideEffect.ShowToast -> handleUiAction(UiAction.ShowToast(effect.message))
            is SettingSideEffect.ShowError -> handleUiAction(UiAction.ShowToast(effect.message))
            else -> Unit
        }
    }

    val state by viewModel.state.collectAsState()
    val colors = AppTheme.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.backgroundPrimary)
    ) {
        Text(
            text = stringResource(Res.string.bottom_item_setting),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(16.dp),
            color = colors.textPrimary
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            SettingSection(title = stringResource(Res.string.settings_app_section)) {
                SettingItem(
                    icon = Icons.Default.Language,
                    title = stringResource(Res.string.settings_language),
                    trailingText = when (state.currentLanguage) {
                        AppLanguage.ENGLISH -> "English"
                        AppLanguage.JAPANESE -> "日本語"
                        AppLanguage.VIETNAMESE -> "Tiếng Việt"
                    },
                    onClick = { viewModel.onChangeLanguageClick() }
                )
                SettingItem(
                    icon = Icons.Default.DarkMode,
                    title = stringResource(Res.string.settings_dark_mode),
                    trailing = {
                        Switch(
                            checked = state.currentTheme == SettingsAppTheme.DARK,
                            onCheckedChange = {
                                viewModel.onChangeThemeClick()
                            }
                        )
                    }
                )
            }

            HorizontalDivider(color = colors.utilityUiBorder)

            PrivacySection(
                consent = state.consent,
                onAnalytics = viewModel::setAnalyticsConsent,
                onCrashReports = viewModel::setCrashReportConsent,
            )

            HorizontalDivider(color = colors.utilityUiBorder)

            // The memo is a demo of the encryption layer with sample text, not a user feature.
            if (showDemoSections) {
                SecureMemoSection(state, viewModel)
            }

            AccountSection(onLogout = { viewModel.logout() })

            AboutSection()
        }
    }
}

@Composable
private fun SecureMemoSection(
    state: SettingState,
    viewModel: SettingViewModel
) {
    val colors = AppTheme.colors

    SettingSection(title = stringResource(Res.string.settings_security)) {
        SettingItem(
            icon = Icons.Default.Lock,
            title = stringResource(Res.string.settings_secure_memo),
            trailingText = stringResource(if (state.isMemoVisible) Res.string.action_hide else Res.string.action_show),
            onClick = {
                if (state.isMemoVisible) {
                    viewModel.hideMemo()
                } else {
                    viewModel.decryptAndShowMemo()
                }
            }
        )

        if (state.isMemoVisible) {
            Text(
                text = state.decryptedMemo.ifBlank { stringResource(Res.string.settings_no_memo) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                color = colors.textPrimary,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }

    HorizontalDivider(color = colors.utilityUiBorder)
}

@Composable
private fun AccountSection(onLogout: () -> Unit) {
    SettingSection(title = stringResource(Res.string.settings_account)) {
        SettingItem(
            icon = Icons.Default.Lock,
            title = stringResource(Res.string.action_logout),
            onClick = onLogout
        )
    }

    HorizontalDivider(color = AppTheme.colors.utilityUiBorder)
}

@Composable
private fun AboutSection() {
    var showLicenses by remember { mutableStateOf(false) }
    val colors = AppTheme.colors

    SettingSection(title = stringResource(Res.string.settings_about)) {
        SettingItem(
            icon = Icons.Default.Info,
            title = stringResource(Res.string.settings_licenses),
            trailingText = stringResource(if (showLicenses) Res.string.action_hide else Res.string.action_show),
            onClick = { showLicenses = !showLicenses }
        )
        if (showLicenses) {
            Text(
                text = OpenSourceNotices.text,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun PrivacySection(
    consent: ConsentChoices,
    onAnalytics: (Boolean) -> Unit,
    onCrashReports: (Boolean) -> Unit,
) {
    SettingSection(title = stringResource(Res.string.settings_privacy_section)) {
        SettingItem(
            icon = Icons.Default.Insights,
            title = stringResource(Res.string.settings_share_analytics),
            trailing = {
                Switch(
                    checked = consent.analytics,
                    onCheckedChange = onAnalytics,
                    modifier = Modifier.testTag("consent_analytics"),
                )
            },
        )
        SettingItem(
            icon = Icons.Default.BugReport,
            title = stringResource(Res.string.settings_send_crash_reports),
            trailing = {
                Switch(
                    checked = consent.crashReports,
                    onCheckedChange = onCrashReports,
                    modifier = Modifier.testTag("consent_crash"),
                )
            },
        )
        Text(
            text = stringResource(Res.string.settings_privacy_note),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.colors.textTertiary,
        )
    }
}

@Composable
private fun SettingSection(
    title: String,
    content: @Composable () -> Unit
) {
    val colors = AppTheme.colors
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(
            text = title,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            color = colors.textSecondary,
            fontWeight = FontWeight.Bold
        )
        content()
    }
}

@Composable
private fun SettingItem(
    icon: ImageVector,
    title: String,
    trailingText: String? = null,
    trailing: @Composable (() -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    val colors = AppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = onClick != null, role = Role.Button) { onClick?.invoke() }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = colors.textPrimary
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) {
            trailing()
        } else if (trailingText != null) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.buttonPrimary
            )
        } else {
            Icon(
                imageVector = Icons.Default.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.textSecondary
            )
        }
    }
}
