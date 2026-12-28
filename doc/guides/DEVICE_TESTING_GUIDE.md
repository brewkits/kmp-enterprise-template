# Device testing

Some security behaviour only exists on real hardware: Android Keystore and its secure
hardware, biometric-bound keys, the iOS Secure Enclave and screen capture. JVM and simulator
tests cannot prove it. This guide lists what is automated on a device and what a person has to
check before a release.

## Automated on-device tests

Run on a connected phone (or an emulator):

```bash
./gradlew :core:storage:connectedAndroidDeviceTest :core:common:connectedAndroidDeviceTest
# with several devices attached: ANDROID_SERIAL=<serial> ./gradlew ...
```

| Test | Proves |
|---|---|
| `KeystoreSecureStorageDeviceTest` | Values round-trip through the real Keystore; the file on disk contains neither entry names nor values; a tampered value is rejected and dropped; both keys live in secure hardware (TEE or StrongBox); a file written by the previous storage (KVault / EncryptedSharedPreferences) is migrated and then deleted. |
| `AppLockKeyDeviceTest` | The app-lock key is hardware-backed, requires biometric authentication and is invalidated by a new biometric enrolment; a cipher that was never authorised by a real biometric (what faking the prompt's success callback yields) cannot enrol or unlock. Skipped without an enrolled strong biometric, so it is skipped on CI emulators. |

CI runs both on an emulator in the E2E job, before the Maestro flows. The secure-hardware and
app-lock assertions need a real device: run them on one before each release.

Last verified on: Pixel 6 Pro, Android 17 (Titan M2 StrongBox), 2026-12-23 — 7/7 passed.

## Manual release checks

These need a person: a biometric cannot be presented from a test, and iOS gives tests no access
to screenshots or the app switcher.

### Android (staging or prod build)

1. **App lock enrolment and unlock.** Sign in, send the app to the background for longer than
   the lock timeout (5 minutes), reopen: the lock screen appears; unlock with a fingerprint.
2. **Biometric change ends the session.** With the app locked, add a fingerprint in system
   settings, reopen the app and unlock: you are signed out and must sign in again.
3. **Lockout escape.** Fail the fingerprint until the sensor locks out: *Sign out* on the lock
   screen still works.
4. **Screen protection.** Screenshots and screen recordings come out black; the recents screen
   shows no content.
5. **Upgrade keeps the session.** Install the previous release, sign in, install this build over
   it: you are still signed in.

### iOS (staging or prod build; `-ScreenShieldForceOn YES` in a debug build)

1. **App lock**, as Android steps 1–3 with Face ID / Touch ID. Changing enrolled faces or
   fingerprints signs you out at the next unlock.
2. **Screenshot.** Take a screenshot inside the app: the content area comes out blank.
3. **Recording and mirroring.** Start a screen recording or AirPlay mirroring: a cover hides
   the app while it runs.
4. **App switcher.** Swipe up to the app switcher: the app's card shows the cover, not content.
5. **Keyboard and touch.** With the shield on, typing in the login form and scrolling lists work
   normally (the shield hosts the UI in a secure layer).
