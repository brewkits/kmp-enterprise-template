package com.kmp.base.core.common.di

import org.koin.core.module.Module

/**
 * Standard interface for all Feature/Core modules to expose their Koin dependencies.
 * This ensures consistency across the multi-module project.
 */
interface KoinModuleProvider {
    /**
     * Returns the Koin module(s) for this component.
     */
    fun provide(): Module
}
