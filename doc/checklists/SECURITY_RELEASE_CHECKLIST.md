# Security Release Checklist

Complete this checklist before every production release to pass security audits.

**Last Updated:** Research Phase-02-11

---

## 1. SSL Certificate Bypass Verification

### ⚠️ Critical: DEV-Only SSL Bypass Must NOT Ship to Production

The codebase contains SSL certificate bypass code for DEV environment:
- **Location:** `core/network/src/androidMain/kotlin/.../Ktor.kt`
- **Purpose:** Trust self-signed certificates during localhost development
- **Risk:** Security audits WILL FAIL if found in production APK

### Verification Steps (MANDATORY)

#### Step 1: Ensure DEV Flavor is Disabled
```kotlin
// Verify in your build.gradle.kts or Environment.kt
buildTypes {
    release {
        // AppFlavor.DEV MUST be false
        buildConfigField("String", "FLAVOR", "\"PROD\"")
    }
}
```

#### Step 2: Enable ProGuard/R8 Minification
```kotlin
// app/build.gradle.kts
android {
    buildTypes {
        release {
            isMinifyEnabled = true  // ✅ MUST be true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
}
```

#### Step 3: Add ProGuard Rules
```proguard
# Copy rules from core/network/proguard-rules.pro to app/proguard-rules.pro
# These rules strip X509TrustManager "Trust All" implementations
```

#### Step 4: Build Release APK
```bash
./gradlew assembleRelease
# or
./gradlew bundleRelease  # For AAB
```

#### Step 5: Verify with APK Analyzer (Android Studio)
1. Open Android Studio
2. **Build > Analyze APK...**
3. Select `app/build/outputs/apk/release/app-release.apk`
4. Use APK Analyzer search:
   - Search for: `X509TrustManager`
   - Search for: `checkServerTrusted`
   - Search for: `TrustAllX509TrustManager`
   - Search for: `hostnameVerifier`

**Expected Result:** ✅ ZERO matches

**If found:** ❌ FAIL - Do NOT release. Fix ProGuard rules.

#### Step 6: Verify with Command Line (Alternative)
```bash
# Extract strings from DEX file
unzip -p app-release.apk classes.dex | strings | grep -i "trustall"
unzip -p app-release.apk classes.dex | strings | grep -i "x509trustmanager"

# Expected output: (empty)
```

#### Step 7: Verify with jadx-gui (Deep Inspection)
```bash
# Install jadx: https://github.com/skylot/jadx
jadx-gui app-release.apk

# Search in code:
# 1. Find class: com.kmp.base.core.network.Ktor
# 2. Verify createHttpClient() method does NOT contain if (flavor == DEV) block
# 3. Verify no X509TrustManager anonymous classes exist
```

---

## 2. Sensitive Data in Logs Verification

### ⚠️ Ensure No PII/Credentials in Production Logs

### Verification Steps

#### Step 1: Disable Debug Logging in Release
```kotlin
// Application.kt or main()
if (BuildConfig.DEBUG) {  // ✅ Only in debug builds
    AppLogger.plant(DebugTree())
    FlowLogger.isEnabled = true
}

// NEVER in production:
// AppLogger.plant(DebugTree())  // ❌
// FlowLogger.isEnabled = true    // ❌
```

#### Step 2: Review SanitizedLogger Configuration
```kotlin
// Verify SanitizedLogger is used in NetworkClient
install(Logging) {
    level = LogLevel.ALL
    logger = SanitizedLogger()  // ✅
}

// NOT:
// logger = Logger.DEFAULT  // ❌ Logs raw sensitive data
```

#### Step 3: Test Sanitization
```kotlin
// Run unit tests to verify sanitization works:
./gradlew :core:network:testDebugUnitTest --tests SanitizedLoggerTest
```

#### Step 4: Manual Log Inspection (Optional)
1. Run release build on device
2. Connect via `adb logcat`
3. Trigger login/payment flows
4. Search logs for:
   - Raw passwords: `grep -i "password.*:" logcat.txt`
   - Tokens: `grep -i "bearer [a-z0-9]" logcat.txt`
   - Credit cards: `grep -E "[0-9]{16}" logcat.txt`

**Expected:** All sensitive values replaced with `[REDACTED]`

---

## 3. Token Storage Security Verification

### Verification Steps

#### Step 1: Verify Encrypted Storage
```kotlin
// Verify SecureStorage is used (NOT SharedPreferences)
// Android: EncryptedSharedPreferences
// iOS: Keychain

// Check Koin module:
single<SecureStorage> {
    KVaultSecureStorage(...)  // ✅ Encrypted
}
```

#### Step 2: Verify No Plain Text Storage
```bash
# Extract SharedPreferences from debug APK
adb shell "run-as <package_name> cat /data/data/<package_name>/shared_prefs/*.xml"

# Expected: Encrypted values (gibberish)
# NOT: Plain text tokens like "eyJhbGc..."
```

---

## 4. Network Security Configuration

### Verification Steps

#### Step 1: Enforce HTTPS
```kotlin
// Verify Environment.kt
sealed class Environment(
    val baseUrl: String,
    val flavor: AppFlavor
) {
    data object Production : Environment(
        baseUrl = "https://api.prod.com",  // ✅ HTTPS only
        flavor = AppFlavor.PROD
    )
}
```

#### Step 2: Review network_security_config.xml
```xml
<!-- res/xml/network_security_config.xml -->
<network-security-config>
    <base-config cleartextTrafficPermitted="false" />  <!-- ✅ No HTTP -->
    <domain-config cleartextTrafficPermitted="true">
        <domain includeSubdomains="true">localhost</domain>  <!-- Only for dev -->
    </domain-config>
</network-security-config>
```

---

## 5. Dependency Vulnerability Scan

### Verification Steps

#### Step 1: Run Dependency Check
```bash
# Check for known vulnerabilities in dependencies
./gradlew dependencyCheckAnalyze

# Review report: build/reports/dependency-check-report.html
```

#### Step 2: Update Vulnerable Dependencies
```bash
# Check for outdated dependencies
./gradlew dependencyUpdates

# Update to latest stable versions
```

---

## 6. Code Obfuscation Verification

### Verification Steps

#### Step 1: Verify ProGuard is Enabled
```kotlin
// app/build.gradle.kts
android {
    buildTypes {
        release {
            isMinifyEnabled = true      // ✅ MUST be true
            isShrinkResources = true    // ✅ Optional but recommended
        }
    }
}
```

#### Step 2: Check Obfuscation Mapping
```bash
# After release build, verify mapping file exists:
app/build/outputs/mapping/release/mapping.txt

# Mapping file is required to:
# 1. Deobfuscate crash reports
# 2. Upload to Play Console for crash analysis
```

---

## 7. Pre-Release Test Suite

### Mandatory Tests Before Release

```bash
# Run all unit tests
./gradlew test

# Run all instrumentation tests
./gradlew connectedAndroidTest

# Run lint checks
./gradlew lint

# Build release APK (must succeed)
./gradlew assembleRelease

# Verify APK signature
apksigner verify --verbose app-release.apk
```

---

## 8. Security Audit Report Template

After completing all checks, fill this template:

```markdown
## Security Audit Report

**Date:** YYYY-MM-DD
**Version:** X.X.X
**Auditor:** [Your Name]

### 1. SSL Bypass Verification
- [ ] DEV flavor disabled in release build
- [ ] ProGuard rules applied
- [ ] APK Analyzer: Zero matches for X509TrustManager
- [ ] Command line check: Zero matches for "trustall"
- [ ] Status: ✅ PASS / ❌ FAIL

### 2. Logging Security
- [ ] Debug logging disabled in release
- [ ] SanitizedLogger configured
- [ ] Unit tests passing
- [ ] Manual log inspection: No PII/credentials
- [ ] Status: ✅ PASS / ❌ FAIL

### 3. Token Storage
- [ ] Encrypted storage verified (EncryptedSharedPreferences/Keychain)
- [ ] No plain text tokens in SharedPreferences
- [ ] Status: ✅ PASS / ❌ FAIL

### 4. Network Security
- [ ] HTTPS enforced
- [ ] network_security_config.xml reviewed
- [ ] Status: ✅ PASS / ❌ FAIL

### 5. Dependencies
- [ ] Dependency vulnerability scan complete
- [ ] No critical vulnerabilities found
- [ ] Status: ✅ PASS / ❌ FAIL

### 6. Code Obfuscation
- [ ] ProGuard enabled
- [ ] Mapping file generated
- [ ] Status: ✅ PASS / ❌ FAIL

### 7. Test Suite
- [ ] All tests passing
- [ ] Release APK builds successfully
- [ ] APK signature valid
- [ ] Status: ✅ PASS / ❌ FAIL

**Overall Status:** ✅ APPROVED FOR RELEASE / ❌ BLOCKED

**Notes:**
[Any additional notes or exceptions]
```

---

## Emergency Rollback Plan

If security issue is discovered in production:

1. **Immediate:** Disable app via Firebase Remote Config (if integrated)
2. **Play Console:** Halt rollout immediately
3. **Fix:** Address security issue
4. **Re-audit:** Complete this checklist again
5. **Release:** New version with hotfix

---

## References

- [OWASP Mobile Security Testing Guide](https://owasp.org/www-project-mobile-security-testing-guide/)
- [Android Security Best Practices](https://developer.android.com/topic/security/best-practices)
- [ProGuard Manual](https://www.guardsquare.com/manual/home)
- [APK Analyzer Documentation](https://developer.android.com/studio/build/apk-analyzer)

---

**Status:** ✅ Active checklist for all production releases
**Maintained by:** Security Team
**Last Updated:** Research Phase-02-11
