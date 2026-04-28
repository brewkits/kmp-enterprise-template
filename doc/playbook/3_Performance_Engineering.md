# Playbook 3: Performance & UX Engineering

## Goals
1. **Cold-Start Efficiency**: Reduce time-to-first-frame.
2. **Smooth Interaction**: Maintain consistent 60/120fps.

## Technical Strategy
- **Baseline Profiles**: Pre-compiles critical UI code (Compose entry points) for Android.
- **Skeleton UI (Shimmering)**: Replaces standard loading spinners to improve perceived performance.
- **Paging 3 KMP**: Lazily loads data to prevent UI thread blockage and memory pressure.

## Why this is Alpha-Grade
1. **User Retention**: Fast cold starts and smooth interactions directly impact business metrics (DAU/MAU).
2. **Battery Efficiency**: Avoiding unnecessary UI rebuilds through `StrongSkipping` feature in Compose compiler.
3. **Professional Polish**: Shimmering effects are standard in market-leading apps.

## Concurrency Performance
Optimized state management ensures the UI thread remains responsive even during heavy background operations.

- **Non-Blocking MVI**: Removed global `Mutex` in `BaseMviViewModel` in favor of `MutableStateFlow.update`. This allows concurrent intents (UI actions) to fire without waiting for a queue, while maintaining state atomicity at the data layer.
- **Atomic Loading Guards**: Using state-based guards in ViewModels to prevent redundant operations from rapid clicks, which reduces unnecessary network and processing load.

---
*Key implementation: `baseline-prof.txt` in `composeApp`, `Shimmer.kt` in `:core:ui`, `BaseMviViewModel.kt` in `:core:common`.*
