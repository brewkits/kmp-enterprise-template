# Code coverage

Coverage is a signal about exercised code, not proof of correctness or security. Interpret it
with the test scope and exclusions for the exact commit.

## Kotlin coverage

The root build aggregates Kover reports for configured modules and enforces a **62% line
coverage floor**. The floor is configured in the root `build.gradle.kts` and may be overridden
locally with `-Pcoverage.min.line=<percent>`. It is a line threshold; this build does not enforce
the 80% line / 70% branch thresholds mentioned in older documents.

```bash
./gradlew koverHtmlReport koverXmlReport
./gradlew koverVerify
```

The report is written under `build/reports/kover/`. Check the Gradle configuration for the
included modules and exclusions. UI, generated code and dependency-injection wiring have
exclusions; a percentage should therefore be read together with those filters.

Kover primarily measures JVM test execution. It does not provide complete coverage data for
Kotlin/Native code compiled for iOS. A passing JVM coverage gate must not be described as full
multiplatform coverage.

## iOS tests and coverage

The repository includes an `iosAppTests` Xcode target. CI runs iOS tests on macOS; inspect
`.github/workflows/ci.yml` for the simulator, test command and whether coverage is blocking.
The helper `scripts/ios_coverage_check.sh` supports report-only and threshold modes; consult its
options before relying on a local result. Xcode coverage covers instrumented Swift targets and
does not automatically provide Kotlin/Native line coverage.

## Writing useful tests

- Cover success, failure, cancellation and boundary behavior for business logic.
- Prefer injected clocks, dispatchers and fakes over sleeps and real network calls.
- Test security-sensitive behavior at the boundary where it is enforced.
- Keep exclusions narrow, documented and reviewed with the coverage change.
- Do not add tests solely to raise the percentage; assertions should verify observable behavior.

## CI evidence

Use the CI run attached to the target commit as the source of truth. Record the commit, report
artifact and any exclusions or platform jobs that did not run. See [the workflow](../../.github/workflows/ci.yml)
and [the local check script](../../scripts/check.sh).
