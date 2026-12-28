# Tour of the demo app

The `demo` build runs against a server inside the app, so nothing here needs a backend. Any
password signs in except `WrongPass`.

## The wallet

Signing in opens the **Wallet** tab of Tessly, a fictional fintech super-app. It shows your
balances, your portfolio's value (read through `:feature:portfolio:api`) and your recent
activity, and the full history pages in from the server. **Send** moves real (demo) money: the
in-process demo server keeps a ledger, so the balance drops and the transfer leads the history.
Money is integer minor units with their currency end to end, never `Double`; yen and dong have no
decimals, dinars have three, and adding two currencies is an error.

Each transfer carries one idempotency key for its whole life: a retry after a failure reuses
it, and the server answers a repeated key with the first result instead of charging again.
Editing the payee or amount starts a new transfer with a new key.

Offline, a transfer is refused by default. With the remote config flag `offline_transfers` on (in
the demo: chaos panel, "Keep offline transfers"), a transfer you confirmed waits in the encrypted outbox under "Waiting to send" and goes
out once when the network is back. You can cancel it until an attempt may have reached the
server; after 24 hours it expires. A refused or expired transfer stays on screen until you have
seen why, and signing out warns you if something is still waiting. This relies on the backend
remembering idempotency keys, which is why it is off until yours does
([contract](../backend/WALLET_API.md)).

## Mini-apps

The **Apps** tab lists the mini-apps installed in the super-app, each with the signature
verifier's own verdict and the permissions its manifest asks for. Opening one goes through
`MiniAppManager.launchApp`, the same path a deep link takes, so the signature check always runs.
*Split the bill* (`:mini_apps:splitbill`) needs no permission and sees only the currency the host
shares; it splits to the cent, giving leftover cents to some payers so the shares always add
up. Demo builds also list *Lucky Coupons*, whose manifest carries a signature nobody made: the
host refuses to open it.

## White-label brands

Brand colours, name and logo come from one `Brand` (`core/ui/.../theme/Brand.kt`) handed to
`AppTheme`; screens read `AppTheme.colors` and `AppTheme.brand`, never a hard-coded colour. The
logo is drawn (`BrandMark`: the brand's gradient and monogram), so a new brand needs no assets.
Gains stay green and losses red in every brand.

The demo's showcase panel switches between three invented brands (Tessly, Verdant Bank, Ember
Pay) at runtime. That restyles the app's own screens only: the launcher name and icon, the
splash screen and iOS's display name come from build resources, so a real white-label build
picks its brand at build time. `scripts/init_project.sh` renames the default brand along with
the app.

## Break it on purpose

The demo build has a floating flask button (bottom right). It opens a **chaos panel** and a
**network inspector**:

| Switch on | What the production code does (watch the Network tab) |
|---|---|
| Device offline | The connectivity plugin refuses the call before any socket work |
| Server outage (503) | 3 retries with exponential backoff, then the circuit breaker opens and rejects calls locally |
| Expire the access token | 401, one token refresh, the request replayed with the new token |
| Slow network | Latency added by the demo server |

The faults are only answers from the in-process demo server; retry, breaker and refresh are the
same code that runs against a real backend. The inspector stores which headers were sent
(bearer, HMAC signature, idempotency key), never their values. `dev` builds get the inspector
only; `staging` and `prod` builds get neither.

## X-ray

The same panel looks inside the running app:

- **X-ray labels**: a switch that outlines every screen with the Gradle module that draws it
  (`:feature:market:impl`, `:feature:login:impl`, a mini-app's id).
- **MVI**: every view model's lifecycle as `GlobalMviObserver` sees it: created, state changes
  (grouped, so a price feed shows as one row with a count), side effects, errors, cleared. Type
  names only; state and effect contents are never recorded.
- **Security**: each protection as the platform reports it, with the call it was read from:
  where the session key lives (`KeyInfo.securityLevel` on Android, the item's
  `kSecAttrAccessible` on iOS), `PRAGMA cipher_version` and the database file's header,
  `FLAG_SECURE` on the window, the app lock, pinning and request signing. An emulator honestly
  shows a software Keystore; the demo build shows the screen shield, pinning and signing as off.

The MVI timeline is installed only in `demo` and `dev` builds; elsewhere the observer records
nothing.
