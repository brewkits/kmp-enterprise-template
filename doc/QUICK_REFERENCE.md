# Developer quick reference

This page lists commands and rules present in the current repository. Environment-specific
release and signing steps are described separately; successful local checks do not certify a
production application.

## Common commands

```bash
# Run the repository's local quality checks
./scripts/check.sh

# Apply formatting
./gradlew spotlessApply

# Run static analysis
./gradlew detekt

# Verify API compatibility and dependency constraints
./gradlew apiCheck :composeApp:dependencyGuard

# Verify the configured aggregate line-coverage floor
./gradlew koverVerify

# Build the Android demo release variant
./gradlew :composeApp:assembleRelease -Papp.env=demo

# Run Maestro end-to-end flows on a connected Android emulator/device
ANDROID_SERIAL=<adb-serial> ./scripts/e2e.sh
```

See [CI](../.github/workflows/ci.yml) for the checks run by automation. Some checks require the
Android SDK, a connected device, or macOS/Xcode and cannot run on every developer machine.

## Module rules

- Feature modules expose contracts through `api` and implementations through `impl`.
- Core modules must not depend on features or mini-app modules.
- API modules must not depend on implementation modules.
- Feature implementations must not depend on other implementations; use the API contract.
- `:composeApp` wires features through `:feature:di-aggregator`.

Gradle enforces these dependency rules during configuration; see the root `build.gradle.kts`.

## Environment and secrets

- Android selects the environment with `-Papp.env=demo|dev|staging|prod`.
- iOS selects it through `APP_ENV` in the local Xcode configuration.
- Only demo configuration is intended to work without project-specific backend settings.
- Keep signing material, service credentials and local configuration out of Git. See
  [the project README](../README.md) and [security policy](../SECURITY.md).

## Coverage scope

The aggregate Kover line-coverage floor is configured in the root `build.gradle.kts` and can be
overridden for local experiments with `-Pcoverage.min.line=<percent>`. This is not a branch
coverage target and does not measure all Kotlin/Native or Swift code. Check the current CI
workflow and generated reports for the exact targets included in a run.
