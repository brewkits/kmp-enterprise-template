package com.kmp.base.core.common.di

import org.koin.core.context.loadKoinModules
import org.koin.core.module.Module

/**
 * Registry to manage and dynamically load/unload feature modules.
 * This is a core component for the SuperApp Platform.
 */
object ModuleRegistry {
    private val loadedModules = mutableSetOf<String>()

    /**
     * Dynamically loads a Koin module if it hasn't been loaded yet.
     * @param featureId A unique identifier for the feature (e.g., "market", "portfolio").
     * @param module The Koin module to load.
     */
    fun loadFeatureModule(
        featureId: String,
        module: Module
    ) {
        if (!loadedModules.contains(featureId)) {
            loadKoinModules(module)
            loadedModules.add(featureId)
            com.kmp.base.core.logger.AppLogger
                .d("DI", "Dynamically loaded module: $featureId")
        }
    }

    /**
     * Check if a feature module is currently loaded.
     */
    fun isModuleLoaded(featureId: String): Boolean = loadedModules.contains(featureId)
}
