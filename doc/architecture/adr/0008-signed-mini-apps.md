# 8. Mini-apps are signed and sandboxed

Status: Accepted

## Context

Mini-apps may come from other teams or partners. A tampered bundle must not run, and a mini-app must not reach the host's data.

## Decision

A mini-app declares a manifest (id, version, entry link, permissions) signed with RSA-PSS by its publisher; `MiniAppManager` verifies it before creating the app's Koin scope, on every launch path. Mini-apps talk to the host only through `MiniAppBridge` and request permissions through a proxy. They register as `single<MiniApp>(named(id))`.

## Consequences

An unsigned or altered manifest is refused and reported (the demo's tampered app shows this). Debug builds accept demo signatures; release builds need the publisher key (`doc/backend/MINIAPP_SIGNING.md`).
