package com.kmp.base.core.ui.sdui

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * Represents a generic UI component driven by the server.
 */
@Serializable
@Immutable
data class SduiComponent(
    val type: String,
    val props: JsonObject? = null,
    val children: List<SduiComponent>? = null
)
