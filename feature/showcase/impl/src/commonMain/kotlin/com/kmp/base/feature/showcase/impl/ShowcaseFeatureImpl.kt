package com.kmp.base.feature.showcase.impl

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.kmp.base.core.network.showcase.ShowcaseTools
import com.kmp.base.feature.showcase.api.ShowcaseFeatureApi
import com.kmp.base.feature.showcase.presentation.ShowcaseOverlayContent
import org.koin.compose.viewmodel.koinViewModel

class ShowcaseFeatureImpl(
    private val tools: ShowcaseTools,
) : ShowcaseFeatureApi {
    @Composable
    override fun ShowcaseOverlay() {
        // Staging and production: no button, no view model, nothing recorded.
        if (!tools.isEnabled) return
        Box(Modifier.fillMaxSize()) {
            ShowcaseOverlayContent(koinViewModel())
        }
    }
}
