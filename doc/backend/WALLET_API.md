# Wallet API

What the app expects from the backend behind the Wallet tab. The in-process demo server
(`core/network/.../DemoWalletServer.kt`) implements it; the client side is
`feature/wallet/impl/.../WalletRemoteDataSource.kt` and `RoomTransferQueue.kt`.

The exact shapes are in [openapi.yaml](openapi.yaml), checked by `OpenApiContractTest`.
Successful bodies are wrapped as `{"data": ...}`, errors as `{"error": {"code": "..."}}`.

## Amounts

Always an integer of minor units plus an ISO 4217 code: `"amountMinor": 2500, "currency": "USD"`
is $25.00, and `"amountMinor": 50000, "currency": "VND"` is 50,000 dong. The number of decimals
is the currency's own (0 for JPY and VND, 3 for KWD), never always two.

## Endpoints

| Endpoint | Answer |
|---|---|
| `GET /v1/wallet` | `accounts`: `[{currency, balanceMinor}]`; the first is the main one |
| `GET /v1/wallet/payees` | `[{id, name, handle}]` |
| `GET /v1/wallet/transactions?cursor=&limit=` | `{items, nextCursor}`, newest first; `nextCursor` is null on the last page |
| `POST /v1/wallet/transfers` | 201 and the new transaction |

A transfer is `{payeeId, amountMinor, currency, note?}` with an `X-Idempotency-Key` header.

## Idempotency

The key names one transfer the user confirmed, not one HTTP request. The app repeats it on every
retry, including retries from the offline queue hours later. The backend must:

1. Store the key, a hash of the request body and the answer **in the same database transaction**
   as the transfer itself.
2. Answer the same key with the same body with the stored answer, and move no money.
3. Refuse the same key with a different body: 422 `idempotency_key_reused`.
4. Answer 409 while the first request with that key is still being processed. The app retries.
5. Keep keys for **at least 7 days**. The app stops sending a queued transfer 24 hours after the
   user confirmed it (`QueuedTransfer.VALID_FOR`); a key forgotten sooner than that can charge
   twice. If you shorten one, shorten the other first.
6. Scope keys to the signed-in user.

**The offline queue is off until you promise this.** Then serve `offline_transfers: "true"` in the
remote config. Turning it off again stops new transfers from being kept; those already waiting
are still sent, so keep honouring their keys.

## How the app reads an answer

| Answer | Meaning for a queued transfer |
|---|---|
| 2xx | Sent |
| 422 `insufficient_funds` | Not sent, the user is told why |
| Any other 4xx, except those below | Refused for good: not sent, the user is told |
| 423 | Transfers are paused: kept, tried again |
| 401, 425, 429 | Not looked at: kept, tried again |
| 408, 409, 5xx, no answer | Unknown: kept, tried again with the same key |

While the outcome is unknown the user cannot cancel the transfer, because it may have gone
through. After 24 hours without an answer the app gives up and asks the user to check their
activity. So **a 4xx must mean that no money moved**, and a transfer that did go through must
appear in the transaction history.
