# Links that open the app

`kmpbase://` links work out of the box. Any app can claim that scheme, so use https links in
e-mails, messages and on the web: the system opens your app only after your domain confirms it.

## Turn them on

1. Set `app.linkHost=links.example.com` in `gradle.properties`. Android gets a verified intent
   filter for that host, and the shared router accepts it on both platforms.
2. iOS: in `Local.xcconfig` set `LINK_HOST` to the same host and
   `APP_ENTITLEMENTS=iosApp/AppLinks.entitlements`. Enable *Associated Domains* for your App
   ID and refresh the provisioning profile.
3. Fill in the two files in [doc/deeplinks](../deeplinks) and serve them over https, without a
   redirect, as `application/json`:
   - `https://links.example.com/.well-known/assetlinks.json`: the SHA-256 of the **Play App
     Signing** certificate (Play Console → App integrity), not of your upload key.
   - `https://links.example.com/.well-known/apple-app-site-association`: team id and bundle id.

## Paths

`https://links.example.com/<path>` opens what `kmpbase://<path>` opens: `wallet`, `apps`, `market`,
`portfolio`, `settings`, `miniapp/<id>`. Unknown paths and debug screens are ignored, and a link
never signs anyone in or sends money.

## Check

```bash
adb shell pm get-app-links com.kmp.base          # the host must be "verified"
adb shell am start -a android.intent.action.VIEW -d "https://links.example.com/market"
xcrun simctl openurl booted "https://links.example.com/market"
```
