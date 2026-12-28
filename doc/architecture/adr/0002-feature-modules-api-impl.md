# 2. Features are split into api and impl modules

Status: Accepted

## Context

A super-app grows by features owned by different teams. When features depend on each other's internals, every change ripples and builds slow down.

## Decision

Every feature is a pair: `:feature:x:api` (interfaces, models, routes; explicit API mode with a checked klib dump) and `:feature:x:impl` (everything else). An impl may depend on any api, never on another impl. The host wires implementations through Koin in `:feature:di-aggregator`. `scripts/make_feature.sh` generates the pair.

## Consequences

The build fails if an impl reaches into another impl, and `apiCheck` fails if a public API changes without its dump. Cross-feature calls go through small interfaces (the wallet reads the portfolio total through `PortfolioRepository`).
