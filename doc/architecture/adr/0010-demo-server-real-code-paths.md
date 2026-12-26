# 10. The demo runs on an in-process server, and only real code paths are shown

Status: Accepted

## Context

A template must run without a backend, yet a demo that fakes reactions teaches nothing.

## Decision

The demo flavour uses an in-process Ktor `MockEngine` with state (a wallet ledger, sessions). Faults (offline, outages, expired or revoked sessions, latency) only change what that server answers; every reaction the UI shows comes from production code, and every figure is read from the running app (network inspector, MVI observer, Keystore, the database).

## Consequences

The demo doubles as an integration test bed (`ChaosTest`, `StressLabTest`, the wallet tests). The demo server is excluded from security scope and coverage, and gated out of staging and production builds.
