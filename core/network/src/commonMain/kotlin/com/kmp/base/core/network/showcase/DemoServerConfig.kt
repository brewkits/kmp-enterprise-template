package com.kmp.base.core.network.showcase

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The demo backend's remote config: what a console such as Firebase Remote Config would hold.
 * The demo server serves it at [CONFIG_PATH]; the chaos panel edits it. The app only learns of
 * a change when it fetches again (on foreground, or when the panel asks), as with a real
 * backend. Values are strings, typed by the reader.
 */
class DemoServerConfig {
    private val _values = MutableStateFlow<Map<String, String>>(emptyMap())
    val values: StateFlow<Map<String, String>> = _values.asStateFlow()

    /** Sets [key], or removes it (the app then falls back to its built-in default) when null. */
    fun set(
        key: String,
        value: String?,
    ) = _values.update { if (value == null) it - key else it + (key to value) }

    companion object {
        const val CONFIG_PATH = "/v1/config"
    }
}
