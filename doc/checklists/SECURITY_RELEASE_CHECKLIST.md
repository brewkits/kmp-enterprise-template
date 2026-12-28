# Application security release review

This checklist is a review aid for applications built from this template. It is not a security
certification. Verify each item against the exact release commit and record evidence; do not
infer safety from obfuscation or a passing unit test alone.

## Configuration and transport

- [ ] Confirm the selected `APP_ENV` / `-Papp.env` is the intended release environment.
- [ ] Confirm release base URLs use HTTPS and match the approved production endpoints.
- [ ] Review certificate pin configuration and expiry/rotation procedures for the target hosts.
- [ ] Confirm development-only TLS behavior cannot be selected by a production build.
- [ ] Review Android network security configuration and iOS App Transport Security settings.
- [ ] Confirm release configuration does not enable cleartext traffic or arbitrary loads.

## Secrets, identity and storage

- [ ] Scan the source tree, Git history, generated artifacts and CI output for credentials or
  private keys. Rotate any credential that was ever committed or exposed.
- [ ] Confirm signing keys and service credentials are stored in the release platform's secret
  store, with restricted access and documented rotation.
- [ ] Review key generation, platform key storage, database encryption and recovery behavior on
  Android and iOS. Test reinstall, backup/restore and key-loss cases.
- [ ] Confirm authentication, refresh-token rotation, sign-out and account-switch behavior with
  the production backend contract.
- [ ] Review deep links, exported Android components, URL handlers and inter-app entry points.

## Privacy, logging and resilience

- [ ] Review logs, analytics, crash reports and network diagnostics for personal or secret data.
- [ ] Verify redaction with tests and inspect representative release logs; do not assume every
  field is sanitized because a logger wrapper is present.
- [ ] Review consent, data collection, retention and deletion behavior for each enabled SDK.
- [ ] Confirm timeout, retry, offline queue and duplicate-request behavior cannot repeat unsafe
  operations or retain user data beyond the documented policy.
- [ ] Review platform privacy manifests, Android permissions and store privacy declarations.

## Build and verification

- [ ] Run the CI checks listed in [`.github/workflows/ci.yml`](../../.github/workflows/ci.yml)
  on the release commit and review failures rather than relying on the green summary alone.
- [ ] Build the actual Android and iOS release variants using the intended production
  configuration. Record artifact hashes and build logs.
- [ ] Verify artifact signatures and signing identity using the platform's supported tools.
- [ ] Review dependency vulnerability and license reports; document accepted risks and owners.
- [ ] Exercise authentication, storage, network failure, upgrade and recovery paths on supported
  OS versions and representative physical devices.
- [ ] Confirm crash reporting, alert ownership, incident response and rollback are operational.

## Store compliance

- [ ] Export compliance: `iosApp/iosApp/Info.plist` declares
  `ITSAppUsesNonExemptEncryption = false` because the template uses only standard cryptography
  (TLS, AES-GCM, SQLCipher, HMAC) to protect the user's own data. Re-confirm with whoever owns
  legal compliance if the product adds proprietary or non-standard cryptography, offers
  encryption as a feature, or is distributed where additional declarations apply (e.g.
  France); change the key and file the required documentation if so.
- [ ] Privacy: `PrivacyInfo.xcprivacy` and the Play Data safety form list the data the product
  actually collects (the template declares none).
- [ ] Permission prompts (`*.lproj/InfoPlist.strings`, Android runtime rationale) exist in every
  shipped language.

## What the template already shows (1.0.0)

The boxes above stay empty: they are for your product, on your release commit. This is what the
template itself can show for each line, in the same order, and what only the product can supply.

| Line | Evidence in this repository | Left to the product |
|---|---|---|
| Environment | A release build stops without an explicit `app.env` | Choose it |
| Base URLs | `Environment.kt`: HTTPS for every flavor | Real hosts |
| Certificate pins | `SslPinningValidationTest`, `SpkiPinTest`, `PinRotationTest` | Real pins, expiry dates |
| Development TLS | Dev trust handling applies to `AppFlavor.DEV` only (`Ktor.kt`) | None |
| Network configuration | `network_security_config.xml`, `Info.plist` | Recheck after edits |
| Cleartext | Off on Android; iOS allows local addresses only | None |
| Credential scan | gitleaks over the whole history: no credential | Your history, artifacts and CI output |
| Signing keys | Read from the CI's secrets, never from the repository | Create, restrict and rotate them |
| Key generation and loss | `DatabaseKeyWrappingTest`, `KeystoreSecureStorageDeviceTest`, `KVaultSecureStorageTest`; backups exclude all data | Reinstall and restore on real phones |
| Sessions | `SessionRaceTest`, `DemoSessionServerTest`, `OpenApiContractTest` | The same against the production backend |
| Links and exported components | `DeepLinkRouterFuzzTest`, `DeepLinkInboxTest`; release manifest read | Your domain |
| Logs, analytics, crash reports | `SanitizedLoggerTest`, `PiiRedactingTreeTest`, `CrashReportsTest`, detekt `NoPrintln` | Any SDK you add |
| Redaction in real release logs | Not inspected with a real backend | Read them |
| Consent and deletion | `ConsentGatedAnalyticsTrackerTest`, `RemoteAccountRemoverTest`, flow `delete_account_flow` | Retention policy |
| Retries and duplicates | `IdempotencyTest`, `RoomTransferQueueTest`, `SyncWorkerRetryTest` | How long the backend remembers a key |
| Privacy manifests and permissions | `PrivacyInfo.xcprivacy`; release permissions read, unused ones removed | Store forms |
| CI on the release commit | Same checks pass locally | A green run |
| Release variants | Minified demo and staging builds run on an emulator | Production build, hashes and logs |
| Signatures | None: nothing is signed | Verify them |
| Vulnerabilities and licences | OSV: none in 372 packages; `NOTICE` | Repeat, record accepted risks |
| Supported versions and devices | Android emulator and iOS simulator only | Physical devices |
| Crash alerts and response | None | Dashboard, owner, rollback |
| Export compliance | `ITSAppUsesNonExemptEncryption = false`, reason above | Confirm |
| Store privacy forms | The template declares no collection | Fill in |
| Permission prompts | English, Vietnamese and Japanese | Languages you add |

## Findings and approval

| Field | Value |
|---|---|
| Commit / version | |
| Environments and platforms reviewed | |
| Evidence links | |
| Open findings and owners | |
| Reviewer and date | |
| Decision | Pending / Approved / Blocked |

Approval applies only to the commit, artifacts, configuration and scope recorded above.
