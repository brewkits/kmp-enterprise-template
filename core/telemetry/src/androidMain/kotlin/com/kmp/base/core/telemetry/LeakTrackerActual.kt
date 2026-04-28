package com.kmp.base.core.telemetry

import java.lang.ref.WeakReference

public actual fun triggerGc() {
    System.gc()
    System.runFinalization()
}

public actual fun createWeakReference(instance: Any): Any = WeakReference(instance)

public actual fun isAlive(weakRef: Any): Boolean {
    return (weakRef as WeakReference<*>).get() != null
}
