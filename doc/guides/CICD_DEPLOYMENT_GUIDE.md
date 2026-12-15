# CI and deployment

This guide is an orientation to the repository workflows, not a promise that deployment
credentials or external services are configured. The workflow files are the source of truth.

## Continuous integration

The current workflow is [`.github/workflows/ci.yml`](../../.github/workflows/ci.yml). It runs
formatting and static checks, Android and iOS verification, coverage, release build checks and
Maestro flows. Job conditions, runner versions, blocking behavior and artifacts can change;
inspect the workflow and the run attached to the commit being reviewed.

Useful local commands:

```bash
./scripts/check.sh
./gradlew spotlessApply
./gradlew detekt
./gradlew apiCheck
./gradlew :composeApp:dependencyGuard
./gradlew koverVerify
```

Maestro flows require a built debug APK, an installed Maestro CLI and a running Android device.
Set `ANDROID_SERIAL` when more than one device is attached:

```bash
./gradlew :composeApp:assembleDebug -Papp.env=demo
ANDROID_SERIAL=<adb-serial> ./scripts/e2e.sh
```

## Optional distribution and deployment workflows

The repository also contains [`firebase-distribution.yml`](../../.github/workflows/firebase-distribution.yml)
and [`deploy.yml`](../../.github/workflows/deploy.yml). Before enabling either workflow, verify
its triggers, permissions, environment protections, secrets and actual deployment target in the
workflow and provider consoles. Do not copy secret values into this guide or repository.

Use short-lived or narrowly scoped credentials where supported. Keep signing keys and service
account credentials in the CI secret store, restrict who can change protected workflows, and
rotate any credential that may have been exposed.

## Release evidence

For each release, record the commit, CI run, artifact hashes, signing identity, environment,
review approval and rollback procedure. A green CI run does not by itself approve a release.
Use the [public release readiness checklist](../checklists/PUBLISH_CHECKLIST.md) and the
[application security review](../checklists/SECURITY_RELEASE_CHECKLIST.md).
