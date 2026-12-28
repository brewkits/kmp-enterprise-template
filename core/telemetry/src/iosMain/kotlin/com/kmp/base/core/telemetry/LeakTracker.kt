package com.kmp.base.core.telemetry

import kotlin.native.ref.WeakReference
import kotlin.native.runtime.GC
import kotlin.native.runtime.NativeRuntimeApi
import kotlin.experimental.ExperimentalNativeApi

@OptIn(NativeRuntimeApi::class)
public actual fun triggerGc() {
    GC.collect()
}

@OptIn(ExperimentalNativeApi::class)
public actual fun createWeakReference(instance: Any): Any = WeakReference(instance)

@OptIn(ExperimentalNativeApi::class)
public actual fun isAlive(weakRef: Any): Boolean {
    @Suppress("UNCHECKED_CAST")
    return (weakRef as WeakReference<Any>).get() != null
}
