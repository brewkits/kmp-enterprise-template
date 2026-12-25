package com.kmp.base.feature.showcase.data

import com.kmp.base.core.common.mvi.GlobalMviObserver
import com.kmp.base.core.common.mvi.MviTimeline
import com.kmp.base.core.network.showcase.ShowcaseTools
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The X-ray view's two pieces of app-wide state: the MVI timeline, installed into
 * [GlobalMviObserver] at startup in showcase builds only, and the module-label switch.
 */
class XRay private constructor(
    val timeline: MviTimeline?,
) {
    private val _labels = MutableStateFlow(false)
    val labels: StateFlow<Boolean> = _labels.asStateFlow()

    fun setLabels(on: Boolean) {
        if (timeline != null) _labels.value = on
    }

    private val _brandId = MutableStateFlow<String?>(null)

    /** The white-label brand picked in the panel; null keeps the build's own. */
    val brandId: StateFlow<String?> = _brandId.asStateFlow()

    fun setBrand(id: String?) {
        if (timeline != null) _brandId.value = id
    }

    companion object {
        /**
         * Creates the X-ray state for [tools]. In showcase builds this installs a timeline in
         * [GlobalMviObserver]; in staging and production it installs nothing, so no MVI event
         * is ever recorded there.
         */
        fun install(tools: ShowcaseTools): XRay {
            val timeline = if (tools.isEnabled) MviTimeline() else null
            GlobalMviObserver.timeline = timeline
            return XRay(timeline)
        }
    }
}
