# 5. Retries for reads only, idempotency keys for writes, one shared token refresh

Status: Accepted

## Context

Mobile networks fail in every way. Retrying blindly duplicates payments; refreshing a token per failing call storms the auth server.

## Decision

The Ktor client retries idempotent methods only, with exponential backoff; a circuit breaker stops hammering a failing service. Every mutating request carries an `X-Idempotency-Key`; a duplicate-sensitive operation creates one key per logical operation and keeps it across retries. Concurrent 401s share a single token refresh, after which every call is replayed.

## Consequences

A lost response can be retried without charging twice. The demo proves the refresh rule: ten parallel calls on a revoked session cause one refresh and ten replays, counted by the network inspector and covered by `ChaosTest`.
