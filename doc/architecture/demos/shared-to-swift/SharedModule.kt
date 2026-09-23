package com.kmp.base.demos.shared_to_swift

import platform.CoreLocation.*
import platform.Foundation.*
import platform.darwin.NSObject
import kotlinx.cinterop.*
import kotlin.coroutines.suspendCoroutine
import kotlin.coroutines.resume

/*
 * Purpose: Illustrates how Kotlin calls into iOS native frameworks
 * via CInterop and integrates 3rd party Swift libraries.
 */

// --- SECTION 1: CINTEROP (Direct calling iOS SDK) ---

/**
 * PROBLEM: Shared Kotlin code needs access to GPS for location,
 * but GPS APIs are completely different on iOS (CoreLocation) and Android (LocationManager).
 * SOLUTION: Use CInterop so Kotlin can directly call the CoreLocation framework.
 */
class IOSLocationProvider :
    NSObject(),
    CLLocationManagerDelegateProtocol {
    private val locationManager = CLLocationManager()

    init {
        locationManager.delegate = this
        println("IOSLocationProvider: Initialized via CInterop")
    }

    suspend fun getCurrentLocation(): String =
        suspendCoroutine { continuation ->
            println("IOSLocationProvider: Requesting location...")

            // This is a direct call to iOS CLLocationManager
            locationManager.requestLocation()

            // Note: Real implementation would handle delegate callbacks properly
            continuation.resume("40.7128° N, 74.0060° W (Mocked)")
        }
}

// --- SECTION 2: ADAPTER PATTERN (Calling Pure Swift Libraries) ---

/**
 * PROBLEM: CInterop only works with Objective-C, NOT with Pure Swift.
 * Many modern iOS libraries (CryptoSwift, Kingfisher, Alamofire) are written
 * entirely in Swift and do not expose an Objective-C API.
 *
 * SOLUTION: Adapter Pattern + DI
 * 1. Kotlin defines an Interface (ICryptoService)
 * 2. Swift creates an Adapter class that implements that interface
 * 3. Swift Adapter calls the 3rd party Swift library internally
 * 4. iOS app injects the Adapter into the Koin/DI container
 * 5. Kotlin receives the interface and calls it normally
 * => Kotlin DOES NOT know it's calling a Swift library, only the Interface!
 */

interface ICryptoService {
    fun encrypt(data: String): String
}

class SecureVault(
    private val cryptoService: ICryptoService
) {
    fun saveSecret(secret: String) {
        println("SecureVault: Encrypting secret...")
        // Kotlin code calls crypto without knowing the implementation
        val encrypted = cryptoService.encrypt(secret)
        println("SecureVault: Secret saved: $encrypted")
    }
}
