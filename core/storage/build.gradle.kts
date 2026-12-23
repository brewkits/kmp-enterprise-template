plugins {
    id("kmp.multiplatform.library")
}

kotlin {
    applyDefaultHierarchyTemplate()
    sourceSets {
        commonMain.dependencies {
            implementation(project(":core:logger"))
            implementation(project(":core:common"))
            implementation(libs.kotlinx.coroutines.core)
            // Unified AES-GCM-256 across platforms (replaces AndroidAesCrypto + IosAesCrypto)
            implementation(libs.cryptography.core)
        }
        androidMain.dependencies {
            implementation(libs.koin.core)
            implementation(libs.cryptography.provider.jdk)
            // Only to read and migrate entries written by the previous storage (KVault, built on
            // the deprecated EncryptedSharedPreferences). Remove once no install can still
            // hold that file.
            implementation(libs.androidx.security.crypto)
        }
        iosMain.dependencies {
            // Keychain access. Android no longer uses KVault (see AndroidKeystoreSecureStorage).
            implementation(libs.kvault)
            implementation(libs.cryptography.provider.apple)
            // cryptography-provider-apple (CommonCrypto) has no AES.GCM case — only
            // cryptography-provider-cryptokit (CryptoKit) implements it on Apple targets.
            implementation(libs.cryptography.provider.cryptokit)
        }

        // Run on a device or emulator: ./gradlew :<module>:connectedDebugAndroidTest
        androidInstrumentedTest.dependencies {
            implementation(libs.androidx.test.runner)
            implementation(libs.androidx.test.junit)
            implementation("org.jetbrains.kotlin:kotlin-test-junit")
        }
        commonTest.dependencies {
            // dependencies are now provided by the convention plugin
        }
    }
}

android {
    namespace = "com.kmp.base.core.storage"
    testOptions {
        unitTests {
            isReturnDefaultValues = true
        }
    }
}
