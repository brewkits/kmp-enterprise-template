import SwiftUI
import SharedModule

/**
 * Purpose: Illustrates SwiftUI calling Kotlin ViewModel with detailed logging.
 */

struct SwiftToSharedDemo: View {
    // Shared ViewModel from Kotlin
    @StateObject var viewModel = SharedLoginViewModel(authRepository: AndroidAuthRepository()) 
    // Note: In real app, use Koin to get the correct repository
    
    var body: some View {
        VStack(spacing: 20) {
            Text("Swift ↔ Kotlin Interop")
                .font(.title)
            
            // Observing Kotlin StateFlow (bridged via SKIE)
            // switch viewModel.uiState { ... }
            
            Button("Login from Swift") {
                print("Swift: User tapped login")
                viewModel.login(user: "swift_user", pass: "ios_pass")
            }
            
            // Example of calling synchronous Kotlin function
            Button("Check Data") {
                let info = IOSDeviceInfo().getInfo()
                print("Swift: Data from Kotlin: \(info)")
            }
        }
        .padding()
    }
}
