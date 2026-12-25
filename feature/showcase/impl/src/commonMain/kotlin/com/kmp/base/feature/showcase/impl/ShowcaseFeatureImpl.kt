package com.kmp.base.feature.showcase.impl

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.kmp.base.core.network.showcase.ShowcaseTools
import com.kmp.base.core.ui.components.LocalXRayLabels
import com.kmp.base.feature.showcase.api.ShowcaseFeatureApi
import com.kmp.base.feature.showcase.data.XRay
import com.kmp.base.feature.showcase.presentation.ShowcaseOverlayContent
import org.koin.compose.viewmodel.koinViewModel

class ShowcaseFeatureImpl(
    private val tools: ShowcaseTools,
    private val xray: XRay,
) : ShowcaseFeatureApi {
    @Composable
    override fun ShowcaseOverlay() {
        // Staging and production: no button, no view model, nothing recorded.
        if (!tools.isEnabled) return
        Box(Modifier.fillMaxSize()) {
            ShowcaseOverlayContent(koinViewModel())
        }
    }

    @Composable
    override fun XRayScope(content: @Composable () -> Unit) {
        if (!tools.isEnabled) {
            content()
            return
        }
        val labels by xray.labels.collectAsState()
        CompositionLocalProvider(LocalXRayLabels provides labels, content = content)
    }

    @Composable
    override fun selectedBrandId(): String? {
        if (!tools.isEnabled) return null
        val id by xray.brandId.collectAsState()
        return id
    }
}
