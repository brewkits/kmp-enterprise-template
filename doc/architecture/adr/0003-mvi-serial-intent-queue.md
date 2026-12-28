# 3. MVI with a serial intent queue

Status: Accepted

## Context

View models updated state from many coroutines; ordering bugs and lost updates were hard to reproduce.

## Decision

All screens use `BaseMviViewModel`: intents run one at a time in call order (`execute`), state changes only through `reduce`, one-shot effects through `postSideEffect`, and anything slow runs in `launchEffect` with an `onFailure` that restores state. `GlobalMviObserver` sees every lifecycle event.

## Consequences

Races between intents are impossible by construction. Blocking work inside `execute` stalls the queue, which the slow-intent watchdog reports. The observer powers logs and the demo's MVI timeline (type names only, never state contents).
