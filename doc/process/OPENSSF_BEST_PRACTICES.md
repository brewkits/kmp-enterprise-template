# OpenSSF Best Practices badge: answers

The badge is earned by filling in the questionnaire at <https://www.bestpractices.dev>
(sign in with GitHub, *Get Your Badge Now*, project URL
`https://github.com/brewkits/kmp-enterprise-template`). Only a maintainer can submit it. This
page lists the answer and the evidence for each *passing* criterion, so the form takes minutes.
Re-check an item if the linked file has changed since.

## Basics

| Criterion | Answer | Evidence |
|---|---|---|
| description_good | Met | README opening paragraph; landing page <https://brewkits.dev/kmp-enterprise-template/> |
| interact | Met | GitHub issues and pull requests; [CONTRIBUTING.md](../../CONTRIBUTING.md) |
| contribution | Met | [CONTRIBUTING.md](../../CONTRIBUTING.md) explains how to propose changes |
| contribution_requirements | Met | CONTRIBUTING.md: `scripts/check.sh` before a PR, Conventional Commits, a bug fix comes with a test that fails without it |
| floss_license / floss_license_osi | Met | Apache-2.0, [LICENSE](../../LICENSE) |
| license_location | Met | `LICENSE` at the repository root |
| documentation_basics | Met | README (quick start, make it yours), `doc/guides/` |
| documentation_interface | Met | Public API of every `api` module is checked by klib dumps (`*/api/*.klib.api`) and documented with KDoc where it is not self-explanatory; guides under `doc/` |
| sites_https | Met | GitHub and the GitHub Pages site are HTTPS-only |
| discussion | Met | GitHub issues and pull requests are public and searchable |
| english | Met | All documentation and code comments are in English |
| maintained | Met | Active commits and releases; see the commit history |

## Change control

| Criterion | Answer | Evidence |
|---|---|---|
| repo_public / repo_track / repo_interim / repo_distributed | Met | Public Git repository on GitHub with full history; every change goes through a pull request |
| version_unique | Met | Semantic version tags (`v1.0.0`, …) |
| version_semver | Met | SemVer, see [CHANGELOG.md](../../CHANGELOG.md) |
| version_tags | Met | Git tags per release |
| release_notes | Met | [CHANGELOG.md](../../CHANGELOG.md) (Keep a Changelog) and GitHub release notes |
| release_notes_vulns | Met | Security fixes are listed under *Security*/*Fixed* in the changelog. [SECURITY.md](../../SECURITY.md) commits to a GitHub Security Advisory for each reported vulnerability (none so far) |

## Reporting

| Criterion | Answer | Evidence |
|---|---|---|
| report_process | Met | Issue templates in `.github/ISSUE_TEMPLATE/` |
| report_tracker | Met | GitHub Issues |
| report_responses / enhancement_responses | Met | Maintainers triage issues; see closed issues and PRs |
| report_archive | Met | GitHub Issues are public and archived |
| vulnerability_report_process | Met | [SECURITY.md](../../SECURITY.md) |
| vulnerability_report_private | Met | GitHub private vulnerability reporting is enabled (SECURITY.md) |
| vulnerability_report_response | Met | SECURITY.md: acknowledgement within 3 business days |

## Quality

| Criterion | Answer | Evidence |
|---|---|---|
| build / build_common_tools | Met | Gradle wrapper and Xcode; `./gradlew :androidApp:assembleDebug` |
| build_floss_tools | Met | Gradle, Kotlin, Android SDK build tools (Xcode is free of charge, required by Apple) |
| test / test_invocation | Met | `./gradlew testAndroidHostTest`; iOS: `iosSimulatorArm64Test` and `xcodebuild test` |
| test_most | Met | Kover enforces a line-coverage floor (67%) in CI |
| test_continuous_integration | Met | `.github/workflows/ci.yml` runs on every pull request and push to `main` |
| test_policy | Met | CONTRIBUTING.md ("a bug fix comes with a test that fails without it"), the PR template checklist, and CI gates (coverage floor, detekt baselines that may only shrink) |
| tests_are_added | Met | Recent pull requests add tests with their changes |
| tests_documented_added | Met | CONTRIBUTING.md and `.github/PULL_REQUEST_TEMPLATE.md` ("A test fails without this change") |
| warnings | Met | detekt, Android lint and spotless run in CI |
| warnings_fixed | Met | CI fails on new detekt findings; baselines may only shrink |
| warnings_strict | Met | Explicit API mode on `api` modules; detekt with the project's strict configuration |

## Security

| Criterion | Answer | Evidence |
|---|---|---|
| know_secure_design / know_common_errors | Met | Architecture decision records in `doc/architecture/adr/` (encrypted data, network resilience, signed mini-apps) |
| crypto_published / crypto_floss | Met | Android Keystore (AES-GCM key wrapping), SQLCipher, cryptography-kotlin (RSA-PSS for mini-app manifests), HMAC-SHA256 request signing: no home-grown algorithms |
| crypto_keylength | Met | AES-256 database keys (Keystore / Keychain); mini-app manifests are verified with RSA-PSS + SHA-256, and publishers should sign with keys of at least 2048 bits |
| crypto_working / crypto_weaknesses | Met | No MD5 or SHA-1 anywhere in the source; SHA-256 throughout |
| crypto_pfs | Met | TLS is provided by the platforms (OkHttp / URLSession) |
| crypto_password_storage | N/A | The app stores no passwords; sessions use tokens in Keystore/Keychain |
| crypto_random | Met | `SecRandomCopyBytes` on iOS, Keystore-generated keys and `SecureRandom` on Android |
| delivery_mitm | Met | HTTPS everywhere; release SBOMs are signed with Sigstore (`release-sbom.yml`) |
| delivery_unsigned | Met | Gradle wrapper validation in CI; no unsigned downloads in the build |
| vulnerabilities_fixed_60_days | Met | No known unpatched vulnerabilities; SECURITY.md targets 30 days for critical/high |
| vulnerabilities_critical_fixed | Met | Same |
| no_leaked_credentials | Met | Secret scanning with push protection is enabled; no credentials in the repository |

## Analysis

| Criterion | Answer | Evidence |
|---|---|---|
| static_analysis | Met | CodeQL (`.github/workflows/codeql.yml`), detekt, Android lint |
| static_analysis_common_vulnerabilities | Met | CodeQL `security-extended` queries |
| static_analysis_fixed | Met | CodeQL findings are fixed (for example the implicit PendingIntent in the push handler) |
| static_analysis_often | Met | CodeQL on every pull request, every push to `main` and weekly |
| dynamic_analysis | Met | Seeded fuzz tests for every parser of untrusted input (deep links, amounts, refresh responses, mini-app manifests) |
| dynamic_analysis_unsafe | N/A | Kotlin and Swift are memory-safe |
| dynamic_analysis_enable_assertions | Met | Tests run with assertions; `require`/`check` guard invariants |
| dynamic_analysis_fixed | Met | Findings are fixed before merge |
