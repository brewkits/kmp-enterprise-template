package com.kmp.base.core.ui.components

import androidx.compose.runtime.Composable
import com.kmp.base.core.common.model.AppUiType

@Composable
expect fun NativeFeaturePlaceholder(
    featureName: String,
    dataSummary: String = "",
    uiType: AppUiType
)
