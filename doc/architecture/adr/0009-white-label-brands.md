# 9. White-label: brand at runtime for UI, at build time for identity

Status: Accepted

## Context

Clients want their own colours, name and logo from one codebase. Launcher icons, app names and splash screens are build resources and cannot change at runtime.

## Decision

Brand colours, name and monogram come from a `Brand` passed to `AppTheme`; screens read theme tokens only and the logo is drawn (`BrandMark`). Gains and losses keep fixed colours in every brand. The launcher identity is set at build time (`scripts/init_project.sh`, product flavours).

## Consequences

A new client needs no new assets for in-app UI. The demo can preview brands at runtime, clearly labelled as in-app only.
