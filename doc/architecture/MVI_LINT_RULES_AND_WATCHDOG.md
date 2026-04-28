# MVI Architectural Guidelines & Lint Rules (Research Phase)

## 🚨 The Core Problem: MVI Queue Blocking
Our `BaseMviViewModel` uses a **Sequential Intent Queue** (via Coroutine Channels) to prevent Race Conditions. This means User Action A must finish before User Action B can start.

If an engineer accidentally places a long-running task (like an API call or Database read) directly inside the queue, **the entire UI freezes**. A button click will not register until the network call completes. 

To prevent this "devastation", the following strict rules apply to all PRs.

---

## 🛑 Rule 1: The Golden Rule of `execute { }`
You **MUST NOT** perform any blocking or suspending work directly inside an `execute { }` block.

**❌ BAD (Will trigger Watchdog Death):**
```kotlin
fun loadData() = execute {
    // ⛔ BLOCKS THE QUEUE: User cannot click anything else while this runs
    val result = repository.fetchData()
    reduce { copy(data = result) }
}
```

**❌ HORRIBLE (Infinite Hang):**
```kotlin
fun listenToSockets() = execute {
    // ⛔ DEADLOCK: collect() runs forever, so the MVI queue never moves to the next intent!
    repository.getFlow().collect { data ->
        reduce { copy(data = data) }
    }
}
```

**✅ GOOD (Background processing):**
```kotlin
fun loadData() = execute {
    reduce { copy(isLoading = true) } // 1. Instant UI update
    
    // 2. Offload to background coroutine immediately
    launchEffect { 
        val result = repository.fetchData()
        
        // 3. Jump back into the queue for a safe state mutation
        execute { 
            reduce { copy(isLoading = false, data = result) } 
        }
    }
}
```

---

## 🐕 Rule 2: The MVI Watchdog (Hard Kill)
To enforce Rule 1, `BaseMviViewModel` is equipped with an aggressive Watchdog coroutine.

1. **50ms Warning**: If an `execute { }` block takes more than 50ms, a `[MVI_PERF] ⚠️ SLOW INTENT DETECTED` warning is logged.
2. **100ms FATAL KILL**: If an `execute { }` block takes more than 100ms, the Watchdog throws an `IllegalStateException` with a `⛔ MVI WATCHDOG FATAL` log. The app **will crash** in Debug/Test modes to prevent this code from ever reaching Production.

**Goal:** An `execute { }` block should strictly take `< 16ms` to guarantee 60fps UI responsiveness.

---

## 🛡️ Rule 3: `Flow.collect` inside `launchEffect { }`
Whenever you need to listen to a WebSocket, Database Flow, or Network Flow, wrap the collection in `launchEffect { }`, and use an inner `execute { }` to mutate the state safely.

**✅ THE ENTERPRISE STANDARD:**
```kotlin
fun observeChatMessages() = execute {
    launchEffect {
        chatRepository.observeMessages().collect { message ->
            execute { // Safely enqueue the state change
                reduce { 
                    val newHistory = (messagesHistory + message).takeLast(500)
                    copy(messagesHistory = newHistory)
                }
            }
        }
    }
}
```

---

## 📦 Rule 4: State Payload Limits (50KB Rule)
Android's `SavedStateHandle` runs synchronously on the Main Thread during Process Death (`onSaveInstanceState`).

- **Limit:** Serialized `State` JSON must not exceed **50KB** (TransactionTooLargeException limit).
- **Rule:** NEVER store raw lists of data (e.g., hundreds of Chat Messages or Market items) inside the MVI State.
- **Enforcement:** `BaseMviViewModel.saveState()` will intercept and silently drop any state exceeding 50,000 characters, logging an `[MVI_STATE] ⛔ saveState() SKIPPED` error.

If your State is too large, implement `PartialSavableState` to return a stripped-down version containing only IDs and Cursors, not full objects.

---

## 🚀 CI/CD Enforcement
These rules are not just "guidelines"—they are enforced by the CI pipeline.

1. **Spotless Check**: Every PR must pass `./gradlew spotlessCheck`. This ensures consistent formatting and helps prevent common MVI anti-patterns (like wildcard imports which can hide dependencies).
2. **Watchdog Failure**: Any Unit Test that triggers the 100ms Watchdog will FAIL the build.
