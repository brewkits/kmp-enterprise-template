package com.kmp.base.core.telemetry

import java.lang.ref.WeakReference

/** The leak tracker (debug builds) has to collect what is unreachable before it can call the rest a leak. */
@Suppress("ExplicitGarbageCollectionCall")
public actual fun triggerGc() {
    System.gc()
    System.runFinalization()
}

public actual fun createWeakReference(instance: Any): Any = WeakReference(instance)

public actual fun isAlive(weakRef: Any): Boolean = (weakRef as WeakReference<*>).get() != null
