# Playbook 4: Lean Modularization & Build Strategy

## Philosophy: "The Faster, The Better"
A slow build is the #1 enemy of developer productivity. We use a **Convention Plugin** approach to ensure a lightning-fast build cycle.

## Technical Strategy
- **Convention Plugins (`build-logic`)**: Encapsulates common configurations into single, reusable plugins.
- **Strict API/Impl Separation**: Every feature is split into an `:api` module (interfaces/models) and an `:impl` module (internal logic). This reduces rebuild times significantly as changes in implementation don't trigger a re-compile of dependent modules.
- **Mason Scaffolding**: Automated module generation using Mason Bricks. Ensures 100% architectural compliance across the team.

## Why this is Industrial-Grade
1. **Compilation Efficiency**: By decoupling API from Implementation, we break the "re-compile the world" chain. Gradle only re-compiles the changed `:impl` module.
2. **Mason Velocity**: Setup time for a new feature module dropped from 15 minutes to 3 seconds.
3. **Strict Visibility**: Enforces explicit public API visibility, ensuring the internal logic of a module is not accidentally exposed.

---
*Key implementation: `build-logic/convention` module.*
