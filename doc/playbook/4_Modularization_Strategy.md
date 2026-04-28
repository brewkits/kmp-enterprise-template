# Playbook 4: Lean Modularization & Build Strategy

## Philosophy: "The Faster, The Better"
A slow build is the #1 enemy of developer productivity. We use a **Convention Plugin** approach to ensure a lightning-fast build cycle.

## Technical Strategy
- **Convention Plugins (`build-logic`)**: Encapsulates common configurations (Android Library, Multiplatform, Compose) into single, reusable plugins.
- **Dependency Version Catalog (`libs.versions.toml`)**: A single source of truth for all library versions to prevent version conflicts across modules.
- **Strict Visibility API Mode**: Enforces explicit public API visibility, ensuring the internal logic of a module is not accidentally exposed.

## Why this is Alpha-Grade
1. **Parallel Compilation**: Gradle can build independent modules (e.g., `:core:storage` and `:core:network`) at the same time.
2. **Onboarding Speed**: New developers don't have to understand the intricacies of Gradle to add a new module; they just apply the `kmp.multiplatform.library` plugin.
3. **Consistency**: No more "missing dependency" errors because of inconsistent configurations across features.

---
*Key implementation: `build-logic/convention` module.*
