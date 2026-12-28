# 8. Mini-apps are signed and get only what the host gives them

Status: Accepted

## Context

Mini-apps may come from other teams. An unapproved one must not run, and none should reach the host's data.

## Decision

A mini-app declares a manifest (id, version, entry link, permissions) signed with RSA-PSS by its publisher; `MiniAppManager` verifies it before creating anything for the app, on every launch path. They register as `single<MiniApp>(named(id))`.

Each launch gets a Koin application of its own, holding the mini-app's modules and one host object, `MiniAppBridge`. `scope`, and `koinInject()` inside `Content`, resolve from it and cannot see the host's. Permissions go through a proxy that refuses undeclared ones.

The build closes the ways around that: ArchitectureGuard limits what a mini-app module may depend on, and the detekt rule `NoHostKoinInMiniApp` forbids Koin's global context in `mini_apps/`.

## Consequences

An unsigned or altered manifest is refused and reported (the demo's tampered app shows this). Debug builds accept demo signatures; release builds need the publisher key (`doc/backend/MINIAPP_SIGNING.md`).

This is not a security boundary against hostile code. Mini-apps are compiled into the host and share its process, and the signature covers the manifest, not the code: the store signature on the app covers that. Review a partner's mini-app like your own code. Code you cannot review belongs in a WebView or another process.
