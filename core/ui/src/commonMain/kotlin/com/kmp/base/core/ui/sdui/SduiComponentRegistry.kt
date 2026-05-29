package com.kmp.base.core.ui.sdui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Maps SDUI types from JSON to actual Compose components.
 * Similar to SDUIComponentRegistry in Flutter.
 */
object SduiComponentRegistry {

    private val registry = mutableMapOf<String, @Composable (JsonObject?, List<SduiComponent>?) -> Unit>()

    init {
        // Register default base components
        register("text") { props, _ ->
            val textValue = props?.get("text")?.jsonPrimitive?.content ?: ""
            Text(text = textValue)
        }

        register("button") { props, _ ->
            val label = props?.get("label")?.jsonPrimitive?.content ?: "Button"
            Button(onClick = { /* Handle SDUI actions here */ }) {
                Text(text = label)
            }
        }

        register("column") { _, children ->
            Column {
                children?.forEach { child ->
                    SduiRenderer(component = child)
                }
            }
        }

        register("row") { _, children ->
            Row {
                children?.forEach { child ->
                    SduiRenderer(component = child)
                }
            }
        }
    }

    /**
     * Registers a new custom component type from feature modules.
     */
    fun register(type: String, composable: @Composable (JsonObject?, List<SduiComponent>?) -> Unit) {
        registry[type.lowercase()] = composable
    }

    @Composable
    fun build(type: String, props: JsonObject?, children: List<SduiComponent>?) {
        val composable = registry[type.lowercase()]
        if (composable != null) {
            composable(props, children)
        } else {
            // Fallback for unknown types
            Text("Unknown component: $type", color = androidx.compose.ui.graphics.Color.Red)
        }
    }
}
