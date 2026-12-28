# Session, remote config and crash reports

The exact shapes are in [openapi.yaml](openapi.yaml), checked by `OpenApiContractTest`.
Endpoints the app calls besides sign-in and token refresh. The demo server answers all of them.

## `POST /v1/auth/logout`

Sent when the user signs out, with body `{"refresh_token": "..."}` and **no** bearer token: the
app has already deleted its tokens. Revoke that refresh token and every access token issued from
it, and answer 2xx. Answer 2xx for an unknown token too, so the endpoint reveals nothing.

It is best effort: offline, the app signs out locally and the call is lost. Refresh tokens
therefore still need an expiry of their own on the server.

With rotating refresh tokens, a refresh can race a sign-out: the app discards tokens that arrive
after the session ended. Revoking the whole token family, not only the token in the body, covers
the pair it never stored.

## `DELETE /v1/account`

Deletes the signed-in user's account; both stores require an app that creates accounts to offer
it. The app asks for confirmation and for biometrics or the device PIN first.

| Answer | The app |
|---|---|
| 2xx | wipes the device and signs out |
| 409 | says the account still holds money or has a transfer in progress; nothing is wiped |
| anything else, or none | says it was not deleted; nothing is wiped |

Revoke every session at once. If the answer is lost, the next call gets 401 and the app signs out.

## `GET /v1/config?platform=ios|android`

Remote config, called signed out as well. Every iOS build uses it; Android builds use Firebase
Remote Config, except the demo. The answer is a flat map of strings:

```json
{"data": {"min_app_version_code": "42", "transfers_enabled": "false"}}
```

| Key | Effect |
|---|---|
| `min_app_version_code` | Builds with a lower build number show the forced update. Differs per platform |
| `transfers_enabled` | `false` greys out Send. The server must refuse transfers itself, with 423 |
| `offline_transfers` | `true` keeps transfers confirmed offline and sends them later. Off by default: see [WALLET_API](WALLET_API.md) |

The other keys are in `core/feature-toggles/.../FeatureToggleService.kt`. A key that is absent means the
built-in default. The app fetches at launch and on every return to the foreground, and keeps the
last good answer across restarts, so removing a key takes effect at the next successful fetch.

## `POST /v1/diagnostics/crashes`

iOS only (Android uses Crashlytics), called signed out as well, and only after the user has
allowed crash reports. One report per call, any 2xx accepts it:

```json
{
  "id": "0b1f…", "kind": "kotlin", "platform": "ios", "appVersion": "1.0.0", "buildNumber": "42",
  "osVersion": "18.2", "occurredAtMillis": 1767225600000, "message": "…", "stackTrace": "…"
}
```

- `kind`: `kotlin` (uncaught exception), `nonfatal` (an error the app logged and survived) or
  `native` (signals, Swift and Objective-C crashes; `stackTrace` is then MetricKit's JSON).
- A report may arrive twice: deduplicate by `id`.
- 400 and 413 make the app drop the report; any other failure makes it try again at next launch.
- Bodies can reach about 200 KB. Limit the rate per address: the endpoint is public.
- Release builds need their dSYM to turn native frames into function names.
