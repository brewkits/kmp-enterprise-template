# Firebase on iOS

Optional. Without it the app registers with APNs directly, and crash reports go to your backend.
Add it if you want one push API for both platforms, or iOS crashes in Crashlytics.

1. In the Firebase console add an iOS app with your bundle id (`APP_BUNDLE_ID`), and put
   `GoogleService-Info.plist` in `iosApp/iosApp/`. It is gitignored; without it Firebase stays off.
2. In Xcode: *File → Add Package Dependencies*, `https://github.com/firebase/firebase-ios-sdk`. Add
   `FirebaseCore`, `FirebaseMessaging` and `FirebaseCrashlytics` to the `iosApp` target.
   `FirebaseSupport.swift` compiles in by itself. Tried with 13.3.0.
3. For readable crash reports, set *Debug Information Format* to *DWARF with dSYM File* and add
   Crashlytics' `run` script as the last build phase, as the Firebase documentation describes.

For push:

4. Enable *Push Notifications* on your App ID, and set
   `APP_ENTITLEMENTS=iosApp/Push.entitlements` in `iosApp/Configuration/Local.xcconfig`.
5. Create an APNs key at developer.apple.com and upload it in the Firebase console, under
   *Project settings → Cloud Messaging*.

## What changes

- **The token your backend gets** (`POST /v1/devices`) is Firebase's, not Apple's. Send through FCM.
- **Payload**: iOS shows a push only if it carries an alert. Put that alert under `apns`, not in a
  shared `notification`: with one of those, Android shows the push by itself while the app is in the
  background, without the app's handling (no amounts on the lock screen, `deepLink`).

  ```json
  {"message": {
    "token": "...",
    "data": {"type": "DEEP_LINK", "title": "Money received", "body": "...", "deepLink": "kmpbase://wallet"},
    "android": {"priority": "high"},
    "apns": {"payload": {"aps": {"alert": {"title": "Money received", "body": "..."}, "sound": "default"}}}
  }}
  ```
- **Crashes** are reported to Crashlytics and still to your backend. Remove one of the two if you
  do not want both.
- **Consent**: collection is off in `Info.plist` and follows the user's crash-report choice.
