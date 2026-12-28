# Request signing (HMAC-SHA256, version 2)

Every request the app sends to its own backend carries an HMAC signature when
`X_API_KEY` is set at build time. This page is the contract a backend implements to
verify it. The client side is `core/network/.../security/HmacRequestSigner.kt`.

The key ships inside the app binary, so the signature is abuse friction (it stops naive
scripted replays and tampering in transit), not authentication. Authenticate users with the
bearer token as usual.

## Headers

| Header | Value |
|---|---|
| `X-Signature-Version` | `2` |
| `X-Timestamp` | Unix time in milliseconds, corrected by the server's `Date` header |
| `X-Nonce` | 32 lowercase hex characters (16 random bytes) |
| `X-Device-ID` | hashed device identifier |
| `X-Signature` | lowercase hex `HMAC-SHA256(key = X_API_KEY bytes, message = canonical request)` |

## Canonical request

Eight lines joined with `\n` (LF), **no trailing newline**, encoded as UTF-8:

```
KMP-HMAC-SHA256-V2
<HTTP method, upper case>
<path exactly as received, percent-encoding included; "/" if empty>
<canonical query>
<X-Timestamp>
<X-Nonce>
<X-Device-ID>
<lowercase hex SHA-256 of the raw body bytes, or UNSIGNED-PAYLOAD>
```

**Canonical query.** Decode the query string into (name, value) pairs, keeping every value of a
repeated name. Encode each name and value as UTF-8 and percent-encode every byte except the RFC
3986 unreserved characters `A–Z a–z 0–9 - _ . ~`, using upper-case hex (`%2F`). Sort the pairs
by encoded name, then by encoded value, and join them as `name=value` with `&`. No query gives
an empty line.

**Body.** The hash of the exact bytes received. A request with no body hashes zero bytes
(`e3b0c442…b855`). A body the client could not read before sending (multipart, streams) is sent
as `UNSIGNED-PAYLOAD`: decide per endpoint whether to accept that.

## Verifying

1. Reject if `X-Signature-Version` is not `2`.
2. Reject if `X-Timestamp` is more than your window (for example 5 minutes) from server time.
3. Reject if `(X-Device-ID, X-Nonce)` was seen inside that window; then remember it.
4. Rebuild the canonical request from what you received, compute the HMAC and compare it to
   `X-Signature` in constant time.

The client re-signs every retry with a new timestamp and nonce, so a strict nonce check does
not break retries.

## Test vector

Key `test-api-key`, request
`POST /v1/orders/a%20b?id=2&id=1&q=H%C3%A0%20N%E1%BB%99i&a%20b=x%26y` with body
`{"amount":100}`, `X-Timestamp: 1700000000000`, `X-Nonce: 00112233445566778899aabbccddeeff`,
`X-Device-ID: device-123`.

Canonical request:

```
KMP-HMAC-SHA256-V2
POST
/v1/orders/a%20b
a%20b=x%26y&id=1&id=2&q=H%C3%A0%20N%E1%BB%99i
1700000000000
00112233445566778899aabbccddeeff
device-123
4d4bbe59c6aad22442cde199a6a8a5f034405fcd78fb5a81c24ef249de1c45f1
```

`X-Signature`: `2b2dc90a57c103bcd46db50b8c151c45dac088b25ff86be6189fe377a3bc2533`

The same vector is asserted in `HmacRequestSignerTest`. Reference implementation in Python:

```python
import hashlib, hmac
from urllib.parse import quote

def enc(s): return quote(s.encode(), safe="-_.~")

def canonical(method, path, query_pairs, ts, nonce, device_id, body: bytes | None):
    q = "&".join(f"{k}={v}" for k, v in sorted((enc(k), enc(v)) for k, v in query_pairs))
    body_line = hashlib.sha256(body).hexdigest() if body is not None else "UNSIGNED-PAYLOAD"
    return "\n".join(["KMP-HMAC-SHA256-V2", method.upper(), path or "/", q, ts, nonce, device_id, body_line])

def signature(key: bytes, canonical_request: str) -> str:
    return hmac.new(key, canonical_request.encode(), hashlib.sha256).hexdigest()
```

## Changes from version 1

Version 1 (no `X-Signature-Version` header) signed `path + timestamp + nonce + query + bodyHash`
with key `apiKey + deviceId`. It had no separators, did not cover the method, kept only the
first value of a repeated query parameter, and did not percent-encode values. It is no longer
produced by the app.
