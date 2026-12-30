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

## Events

- **`Relay` can lose an event** when its only collector is cancelled just as it receives one. It
  carries global navigation and `GlobalMviEvents`, which may have several collectors, so
  `EventQueue` cannot replace it as it is.

## Product placeholders

- iOS analytics events are only logged: there is no analytics SDK or backend for them.

- App Links / Universal Links are off until you set a domain you own
  ([doc/guides/APP_LINKS.md](doc/guides/APP_LINKS.md)).
