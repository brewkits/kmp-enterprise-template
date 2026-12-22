package com.kmp.base.core.ui.sdui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Maps SDUI types from JSON to actual Compose components.
 * Similar to SDUIComponentRegistry in Flutter.
 */
object SduiComponentRegistry {
    private val lock = kotlinx.atomicfu.locks.SynchronizedObject()
    private val registry = mutableMapOf<String, @Composable (JsonObject?, List<SduiComponent>?) -> Unit>()

    /**
     * Optional callback to handle button click actions from Server-Driven UI (e.g. dynamic routing).
     * Decouples the UI component module from the Navigation module.
     */
    @kotlin.concurrent.Volatile
    var onButtonClick: ((actionUrl: String) -> Unit)? = null

    init {
        // Register default base components
        register("text") { props, _ ->
            val textValue = props.string("text") ?: ""
            Text(text = textValue)
        }

        register("button") { props, _ ->
            val label = props.string("label") ?: "Button"
            val actionUrl = props.string("actionUrl")
            Button(onClick = {
                actionUrl?.let { url ->
                    onButtonClick?.invoke(url)
                }
            }) {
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
    fun register(
        type: String,
        composable: @Composable (JsonObject?, List<SduiComponent>?) -> Unit
    ) {
        kotlinx.atomicfu.locks.synchronized(lock) {
            registry[type.lowercase()] = composable
        }
    }

    @Composable
    fun build(
        type: String,
        props: JsonObject?,
        children: List<SduiComponent>?
    ) {
        val composable = kotlinx.atomicfu.locks.synchronized(lock) {
            registry[type.lowercase()]
        }
        if (composable != null) {
            composable(props, children)
        } else {
            // Unknown type (e.g. a server payload newer than this app): render nothing. This used
            // to show red "Unknown component: <type>" text to users in every build.
            androidx.compose.runtime.LaunchedEffect(type) {
                com.kmp.base.core.logger.AppLogger
                    .w("SDUI", "No renderer registered for component type '$type'; skipped")
            }
        }
    }
}

/** The string value of [key], or null when it is missing or is not a primitive. */
private fun JsonObject?.string(key: String): String? = (this?.get(key) as? JsonPrimitive)?.contentOrNull
