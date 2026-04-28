package com.kmp.base.core.miniapp.api

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Global registry of all available Mini-Apps.
 *
 * In a production Super-App, this could be populated dynamically from a remote config
 * or a downloaded bundle list. For this research phase, it is populated during DI init.
 */
class MiniAppRegistry {
    private val _registeredApps = MutableStateFlow<Map<String, MiniApp>>(emptyMap())
    val registeredApps: Flow<Map<String, MiniApp>> = _registeredApps.asStateFlow()

    fun register(app: MiniApp) {
        _registeredApps.update { it + (app.manifest.id to app) }
    }

    fun getApp(id: String): MiniApp? = _registeredApps.value[id]

    fun getAllApps(): List<MiniApp> = _registeredApps.value.values.toList()

    fun registerAll(apps: List<MiniApp>) {
        apps.forEach { register(it) }
    }
}
