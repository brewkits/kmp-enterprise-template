# Security review against OWASP MASVS 2

Self-review of the template's own code, made on 2026-12-27 for release 1.0.0. It is not a
certification or an independent penetration test: a product that handles real money needs one.

Severity is for an app in production with a real backend. Demo-only parts (`MockNetworkEngine`,
`DemoWalletServer`, the demo mini-app key) are out of scope, as in [SECURITY.md](../../SECURITY.md).

**Result: no open finding of high or medium severity.** Eight findings were fixed during the
review; four low-severity points are accepted, with the reason.

## Findings fixed in this review

| # | Severity | Finding | Fix | Held by |
|---|---|---|---|---|
| 1 | Medium | iOS: `URLSession`'s default cache may write API responses (balances, transfers) to a plain file in `Library/Caches` | No URL cache in `Ktor.kt` (iOS) | `ResponseCacheTest`: a real server that allows caching; it fails without the fix |
| 2 | Medium | Android: another app's overlay could cover the transfer review and mislead the user into confirming (tapjacking) | Android 12+: the system hides such windows (`MainActivity.blockOverlays()`, staging and production). Android 8 to 11: covered touches are dropped, also in the sheets and dialogs that confirm a transfer, delete the account or unlock (`IgnoreCoveredTouches`) | `IgnoreCoveredTouchesTest`; window flag seen on a minified staging build |
| 3 | Medium | A restored session was locked by a coroutine racing the splash screen, so a screen could be drawn before the lock | `AppViewModel` locks before `isInitializing` ends | `AppViewModelSecurityTest`, "locked before the splash ends" |
| 4 | Low | Android 8 to 10: another app could place its screen in this app's task (StrandHogg) | Empty `taskAffinity` | `AndroidManifest.xml` |
| 5 | Low | `println` in the mini-app host and the iOS database code reached the release log, past the redaction | `AppLogger` everywhere | detekt rule `NoPrintln` fails the build |
| 6 | Low | A library added the `SCHEDULE_EXACT_ALARM` permission, which the app never uses | Removed in the manifest | `AndroidManifest.xml` |
| 7 | Low | The lock screen left the strips behind the status bar and the home indicator uncovered | `fullScreenDialogProperties()` | Seen on the iOS simulator and an Android emulator |
| 8 | Low | The notification and analytics questions could open on top of the lock screen | Not asked while locked | iOS flow: restart while signed in, only the lock screen shows |

## Controls

| Control | How it is met | Evidence |
|---|---|---|
| **STORAGE-1** Sensitive data is stored securely | Tokens: AES-256-GCM under an Android Keystore key, entry names HMAC'd; iOS Keychain, `AfterFirstUnlockThisDeviceOnly`. Database: SQLCipher, its key wrapped by Keystore or held in the Keychain. | `KeystoreSecureStorageDeviceTest`, `KVaultSecureStorageTest`, `DatabaseEncryptionTest`, `SqlCipherDriverTest` |
| **STORAGE-2** No leakage | Backups and device transfers exclude everything (`data_extraction_rules.xml`, `backup_rules.xml`). Release logs drop debug and info and redact the rest. Screenshots and the app switcher are covered. No clipboard use. | `PiiRedactingTreeTest`, `SanitizedLoggerTest`, `LogSanitizationTest`, `NoPrintln`; storage dump below |
| **CRYPTO-1** Strong, current cryptography | AES-256-GCM, HMAC-SHA-256, RSA-PSS, HKDF; no MD5, SHA-1, ECB, or non-cryptographic random for secrets (`Random` is used for trace ids, jitter and demo prices only). | `AesCryptoTest`, `HmacRequestSignerTest`, `MiniAppSignatureVerifierTest`, `NonceTest` |
| **CRYPTO-2** Key management | Keys are generated on the device, in secure hardware where there is any, and are never exported. The database key and the field key are derived apart. | `SecureEncryptionKeyProviderTest`, `AndroidDatabaseSecurityKeyProviderTest`, `KeystoreSecureStorageDeviceTest` |
| **AUTH-1** Authentication follows best practice | Short-lived access token, rotating refresh token, one refresh at a time; sign-out and account deletion revoke on the server; a late refresh cannot revive a session. | `SessionRaceTest`, `NetworkClientTest`, `RefreshResponseFuzzTest`, `OpenApiContractTest` |
| **AUTH-2** Local authentication is bound to a key | The app lock succeeds only when hardware releases a secret after a strong biometric; new biometrics invalidate it. A forged success callback has no key to use. | `AppLockKeyDeviceTest`, `AppLockManagerTest`, `AppViewModelSecurityTest` |
| **AUTH-3** Step-up for sensitive actions | Transfers and account deletion ask for authentication again. | `WalletViewModelTest`, `RemoteAccountRemoverTest`, E2E `wallet_send_flow`, `delete_account_flow` |
| **NETWORK-1** Secure traffic | HTTPS only on both platforms; user-installed CAs are trusted in debug builds only; Certificate Transparency on Android. | `network_security_config.xml`, `Info.plist` |
| **NETWORK-2** Pinning for the app's own hosts | Same policy on both platforms: any certificate of the chain; a missing pin for the API host, or a placeholder, refuses the connection. | `SslPinningValidationTest`, `SpkiPinTest`, `PinRotationTest` (a whole rotation against a TLS server) |
| **PLATFORM-1** Safe inter-process communication | Only `MainActivity` is exported by the app; links are parsed against a fixed list of pages, need sign-in, and never open debug screens in release; `PendingIntent`s are immutable and explicit. | `DeepLinkRouterTest`, `DeepLinkRouterFuzzTest`, `DeepLinkInboxTest`, `SystemTrayPushHandlerTest`; release manifest below |
| **PLATFORM-2** WebViews | None. Links from the server open in the system browser, `https` only. | `DeepLinkRouterTest` (`isSafeWebUrl`) |
| **PLATFORM-3** Safe user interface | `FLAG_SECURE` and overlay blocking on Android; app-switcher and capture covers on iOS; passwords are masked and wiped from state once sent. | `MainActivity`, `ScreenShield.swift`, `LoginViewModelCommonTest` |
| **CODE-1** Current platform | minSdk 26, targetSdk 36, iOS 18.2. | `gradle/libs.versions.toml` |
| **CODE-2** Enforced updates | A minimum version from the backend blocks the app until it is updated. | E2E `force_update_flow` |
| **CODE-3** No known vulnerable components | Dependencies are locked and scanned on every CI run. | OSV: 372 packages, no known vulnerability (2026-12-27) |
| **CODE-4** Untrusted input is validated | Links, money, refresh responses and mini-app signatures are tested with random input. | `*FuzzTest`, `*PropertyTest` |
| **RESILIENCE-1** Platform integrity | Root and jailbreak heuristics warn the user; Play Integrity and App Attest send a verdict to the server. | `SecurityCheckerTest`, `DeviceAttestorTest` |
| **RESILIENCE-2** Tampering | Requests are signed over method, path, query, body, time and nonce; replays are refused; mini-app manifests are signed. | `HmacPluginTest`, `DemoRequestVerifierTest`, `ManifestSignatureFuzzTest`, E2E `request_tampering_flow` |
| **RESILIENCE-3, 4** Static and dynamic analysis | R8 shrinks and renames release builds. No anti-debugging or anti-hooking. | Accepted, see below |
| **PRIVACY-1 to 4** | Analytics and crash reports are off until the user agrees; no advertising id; account deletion in the app; privacy manifest and policy link. | `ConsentGatedAnalyticsTrackerTest`, `StoredPrivacyConsentTest`, `CrashReportsTest`, `RemoteAccountRemoverTest` |

## Accepted, low severity

- **The request-signing key ships in the app** and can be extracted by a determined attacker. It
  raises the cost of tampering; it does not prove who is calling. The server must authorise by
  session, and use the attestation verdict for sensitive actions (`doc/backend/REQUEST_SIGNING.md`).
- **No anti-debugging or anti-hooking.** Such checks need constant upkeep and a commercial product
  does them better. Server-side attestation is the control to rely on.
- **Third-party keyboards are allowed.** Blocking them would take away the Vietnamese keyboards
  many people type with. Password fields use the system's secure entry.
- **iOS allows cleartext to local network addresses** (`NSAllowsLocalNetworking`), which developers
  need. No release environment has such an address.

## What was run

| Check | Result |
|---|---|
| `gitleaks git .` over the whole history (506 commits) | 7 hits, none a credential: Ktor source files once committed by mistake, and a test fixture for the log redaction |
| `osv-scanner` on the release runtime classpath | 372 packages, no known vulnerability |
| Files the app leaves on an Android device after sign-in and a transfer | Tokens, email, payee, transactions and balances are in no file as plain text. The database has no SQLite header (encrypted); `secure_store_v3.xml` holds hashed names and ciphertext |
| Files the app leaves on an iOS simulator after sign-in | Same result; the database has no SQLite header. The demo build makes no network calls, so the response cache is tested apart (`ResponseCacheTest`) |
| Pictures iOS keeps of the app (`SplashBoard`), with the staging/production screen shield on | Blank, or the shield cover; no content |
| Minified staging build on an Android 14 emulator, dummy pins | Starts to the sign-in screen; window is `SECURE` and hides overlays; a screenshot is refused |
| App lock and transfer approval on an emulator with a PIN | Locked after a restart; the PIN unlocks; a transfer asks for it again |
| Manifest of the minified release build | Not debuggable, no backup, no cleartext. Exported: `MainActivity`, and four library components that only the system or Google Play services may call (`C2DM SEND`, `BIND_JOB_SERVICE`, `DUMP`) |

## Still needs a person or an account

- App lock, screenshots and the app switcher on real phones
  ([device testing guide](../guides/DEVICE_TESTING_GUIDE.md#manual-release-checks)).
- Pins, signing keys, Play Integrity and App Attest with the product's own accounts and backend.
- An independent penetration test of the product and its backend.
