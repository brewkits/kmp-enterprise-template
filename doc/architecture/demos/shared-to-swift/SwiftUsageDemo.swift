import SwiftUI
import SharedModule // Your Kotlin framework

/**
 * Purpose: Illustrates how Swift uses Kotlin code that has implemented CInterop
 * and how to create an Adapter for 3rd party Swift libraries.
 */

// --- 1. Pure Swift Library (Mock) ---
// Imagine this is CryptoSwift (SPM)
struct CryptoSwiftMock {
    func aesEncrypt(data: String) -> String {
        return "Encrypted[\(data)]"
    }
}

// --- 2. Adapter Pattern ---
/**
 * - CryptoSwift is a Pure Swift library (no @objc)
 * - Swift creates a class that implements ICryptoService (Kotlin interface)
 * - Inside the adapter, call CryptoSwift
 * - Inject the adapter into Koin (Kotlin DI)
 * - Kotlin only knows the Interface, not the implementation
 */
class CryptoSwiftAdapter: ICryptoService {
    private let crypto = CryptoSwiftMock()
    
    func encrypt(data: String) -> String {
        print("Swift: Adapter calling CryptoSwift...")
        return crypto.aesEncrypt(data: data)
    }
}

// --- 3. Usage in SwiftUI ---
struct SwiftUsageDemo: View {
    let locationProvider = IOSLocationProvider()
    
    var body: some View {
        VStack {
            Button("Get Location (CInterop)") {
                Task {
                    let loc = try? await locationProvider.getCurrentLocation()
                    print("Swift: Got location from Kotlin: \(loc ?? "Unknown")")
                }
            }
            
            Button("Save Secret (Adapter Pattern)") {
                // Initialize Kotlin class with Swift adapter
                let adapter = CryptoSwiftAdapter()
                let vault = SecureVault(cryptoService: adapter)
                
                vault.saveSecret(secret: "MyPassword123")
            }
        }
    }
}
