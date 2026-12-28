# Architecture decision records

| # | Decision |
|---|---|
| 0001 | [Record architecture decisions](0001-record-architecture-decisions.md) |
| 0002 | [Features are split into api and impl modules](0002-feature-modules-api-impl.md) |
| 0003 | [MVI with a serial intent queue](0003-mvi-serial-intent-queue.md) |
| 0004 | [Local data is encrypted, keys live in platform keystores](0004-encrypted-local-data.md) |
| 0005 | [Retries for reads only, idempotency keys for writes, one shared token refresh](0005-network-resilience.md) |
| 0006 | [Money is integer minor units](0006-money-as-minor-units.md) |
| 0007 | [Transfers are online-only, never queued in the outbox](0007-transfers-online-only.md) (superseded by 0011) |
| 0008 | [Mini-apps are signed and get only what the host gives them](0008-signed-mini-apps.md) |
| 0009 | [White-label: brand at runtime for UI, at build time for identity](0009-white-label-brands.md) |
| 0010 | [The demo runs on an in-process server, and only real code paths are shown](0010-demo-server-real-code-paths.md) |
| 0011 | [A transfer confirmed offline waits in the outbox, for a limited time](0011-offline-transfer-queue.md) |

New decision: copy the shape of an existing record, take the next number, and link the
record it supersedes, if any.
