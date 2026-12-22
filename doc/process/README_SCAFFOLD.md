# 🚀 KMP Alpha Scaffolding System

Welcome to the **Rocket Launch Toolset** for KMP Alpha development. These scripts are designed to move a project from "Concept" to "Production Architecture" in minutes.

---

## 🛠️ The Core Toolkit

### 1. `rename_project.sh` (The Bootstrapper)
**Purpose**: Prepare the base for a new client or project.
- **What it does**: 
    - Renames all package occurrences (`com.kmp.base` -> your package).
    - Renames the Project Name in Gradle and UI.
    - Reorganizes the directory structure to match the new package.
- **Usage**:
  ```bash
  ./scripts/scaffold/rename_project.sh com.company.myapp "My Awesome App"
  ```

### 2. `apply_tier.sh` (The Architect's Compass)
**Purpose**: Configure the complexity level of the architecture.
- **Tiers**:
    - `mvp`: Disables complex security (SSL pinning notes), enables lean flags.
    - `standard`: The default KMP Base configuration.
    - `Alpha`: Enables hardened security flags and stricter audit requirements.
- **Usage**:
  ```bash
  ./scripts/scaffold/apply_tier.sh Alpha
  ```

### 3. `make_feature.sh` (The Feature Factory)
**Purpose**: Rapidly add new features following **Clean Architecture**.
- **Generates**:
    - `:feature:<name>:api` (Contract module).
    - `:feature:<name>:impl` (Presentation, Data, DI).
    - `ViewModel` with MVI boilerplate.
    - `Repository` + `RepositoryImpl`.
    - `Compose UI Screen` template.
    - `Koin Module` registration in `:feature:di-aggregator`.
    - A `ViewModelTest` covering the loaded and error states.
- **Usage**:
  ```bash
  ./scripts/make_feature.sh chat
  ```
- The generated feature compiles on Android and iOS and passes its tests, detekt and spotless
  as generated (the older `generate_feature.sh` / `create_feature.sh` did not and were removed).

---

## 🏗️ Architecture Design Principles
This system enforces the **Strict API/Impl Pattern**:
1. **API Module**: Contains ONLY interfaces and public models. Features depend on each other's APIs, never implementations. This reduces compilation time by 40-60% in large projects.
2. **Impl Module**: Contains internal logic, UI, and DI. It depends on its own API.
3. **MVI (Model-View-Intent)**: Every generated ViewModel follows the sequential, safe intent processing pattern found in `BaseMviViewModel`.

---

## 🧪 Verification Plan
After scaffolding:
1. Run `./gradlew projects` to verify module inclusion.
2. Run `./gradlew clean build -Papp.env=demo` to ensure all package renames are consistent (a variant-less build includes the release variant, which needs an explicit environment).
3. Check `settings.gradle.kts` to see your new feature modules.

> **Principal Architect's Note**: 
> *"A project's health is determined in its first hour. Standardizing the scaffolding ensures that even the most junior developer produces code that follows the Senior Architect's vision. Scale with discipline."*
