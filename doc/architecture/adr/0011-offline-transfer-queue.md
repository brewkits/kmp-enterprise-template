# 11. A transfer confirmed offline waits in the outbox, for a limited time

Status: Accepted. Supersedes [7](0007-transfers-online-only.md)

## Context

Decision 7 refused transfers offline, for two reasons: the outbox kept only the latest task of a
type, and money must not move at an unexpected later time. The first no longer holds (each
transfer is its own row with its own idempotency key). The second still does.

## Decision

Off by default (`Feature.OFFLINE_TRANSFERS`): offline, a transfer is refused and the form keeps
its key. The backend turns it on by remote config once it meets the contract below. Then a
transfer the user reviewed and confirmed while offline is kept in the encrypted outbox and sent
when the network is back. What keeps it from surprising anyone:

- It is only sent within 24 hours of being confirmed.
- It is listed under "Waiting to send" and can be cancelled until an attempt may have reached the
  server. From then on its outcome is unknown, and only the server's answer settles it.
- Temporary failures are retried with the same key; a permanent refusal is not. Whatever ends
  without being sent stays on screen until the user has seen why.
- Signing out asks first when transfers are waiting; a session that ends by itself says so.

## Consequences

The backend must remember idempotency keys for much longer than those 24 hours
([contract](../../backend/WALLET_API.md)). A backend that cannot leaves the flag off, which keeps
decision 7. Switching it off later does not drop transfers already waiting.
