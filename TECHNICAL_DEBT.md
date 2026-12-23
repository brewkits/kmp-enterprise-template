# Technical debt

Known compromises, each with why it exists and what removes it. Keep entries short; delete
them when resolved.

## Storage

- **`androidx.security:security-crypto` (deprecated) is still a dependency** of
  `core:storage` on Android, only so `LegacyStoreMigration` can read the file KVault wrote
  before `AndroidKeystoreSecureStorage` replaced it. Remove the dependency and the migration
  once no supported install can still hold `enterprise_secure_store_v2.xml` (a release or two
  after the storage change ships).
- **iOS reinstall detection** (`SecureStorageFactory.ios.kt`) checks the database file at a
  hard-coded path. If the database location changes, update that path, or every user is signed
  out on the update that moves it.

## Security

- **iOS screenshot blocking** (`iosApp/iosApp/base/ScreenShield.swift`) relies on the private
  view layout of a secure `UITextField`; iOS has no public API for it. If a future iOS changes
  the layout, the shield falls back to hosting the content normally and logs it (the
  app-switcher and capture covers keep working). Re-check on every major iOS release.
- **App lock falls back to a non-hardware-bound prompt** on devices with no strong (class 3)
  biometric enrolled, where no biometric-bound key can exist.

## Product placeholders

- No Android App Links / iOS Universal Links: the `https://kmpbase.com` hosts accepted by
  `DeepLinkRouter` need `assetlinks.json` / `apple-app-site-association` and an `autoVerify`
  intent filter / Associated Domains entitlement.

## API dumps miss androidMain-only public API

Since AGP 9, contract modules use the `com.android.kotlin.multiplatform.library` target, which
binary-compatibility-validator cannot read (KT-85950, fix expected in Kotlin 2.4.20). `apiCheck`
therefore validates the klib dump (`api/*.klib.api`), which covers all commonMain declarations
but not public API declared only in androidMain. When the project moves to Kotlin 2.4.20+,
switch to the Kotlin Gradle plugin's built-in `abiValidation` and restore the JVM dump.

