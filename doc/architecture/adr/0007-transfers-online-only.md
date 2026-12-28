# 7. Transfers are online-only, never queued in the outbox

Status: Superseded by [11](0011-offline-transfer-queue.md)

## Context

The outbox replays writes made offline. It replaces any unsent task of the same type, because for profile edits only the latest value matters.

## Decision

Money transfers are never written to the outbox. Offline, the connectivity check refuses the transfer before it leaves the device and the user is told nothing was sent.

## Consequences

Two transfers can never silently merge into one, and money never moves at an unexpected later time. The trade-off is that users must be online to send money, which is what they expect from a bank.
