# Security policy

## Reporting a vulnerability

**Please do not open a public issue, discussion or pull request for a vulnerability.**

Report it privately through GitHub's private vulnerability reporting: the **Report a
vulnerability** button on the repository's **Security** tab. Please include:

- what you found and where (file, commit, build flavour);
- how to reproduce it, ideally with a minimal proof of concept;
- the impact as you understand it (what an attacker gains, under which conditions);
- whether you would like to be credited, and under which name.

## What to expect

The maintainers aim to:

| Step | Target |
|---|---|
| Acknowledge the report | within 3 business days |
| Confirm or rule out the issue, with a severity (CVSS v3.1) | within 10 business days |
| Ship a fix on `main` | critical/high: 30 days · medium: 60 days · low: next planned change |
| Publish a GitHub Security Advisory (and request a CVE when it applies) | when the fix is merged |

We follow coordinated disclosure: please give us up to 90 days from your report, or until a
fix is published if that is sooner, before disclosing publicly. We will keep you informed and
credit you in the advisory unless you prefer otherwise.

We will not pursue or support legal action against good-faith research that respects this
policy: it avoids privacy violations, data destruction and service disruption, uses only
accounts and devices you own, and gives us reasonable time to fix the issue.

## Scope

In scope: the code in this repository (the shared modules, the Android and iOS apps, the build
logic, the scripts and the CI workflows).

Out of scope:

- The in-process **demo backend** (`MockNetworkEngine`, `DemoWalletServer`) and the debug-only
  demo signatures for mini-apps: they exist so the template runs without a server and are never
  meant for production (see [What is real and what is not](README.md#what-is-real-and-what-is-not)).
- Apps built from this template: each is responsible for its own review, keys, backend and
  releases. Report issues in such an app to its owner.
- Vulnerabilities in third-party dependencies with no exploitable path in this code (report
  them upstream; Dependabot and OSV scanning track them here).

## Supported versions

| Version | Supported |
|---|---|
| `main` | ✅ |
| Latest release | ✅ |
| Older releases | ❌ (update to the latest release) |

## Verifying a release

Every release carries an SPDX SBOM signed keylessly with Sigstore. To check that it was
produced by this repository's release workflow:

```bash
cosign verify-blob sbom.spdx.json \
  --bundle sbom.spdx.json.sigstore.json \
  --certificate-identity-regexp 'https://github.com/brewkits/kmp-enterprise-template/\.github/workflows/release-sbom\.yml@.*' \
  --certificate-oidc-issuer https://token.actions.githubusercontent.com
```

Store bundles built by the deploy workflow carry SLSA build provenance
(`gh attestation verify <file> --repo brewkits/kmp-enterprise-template`).

## How the project protects itself

Code scanning (CodeQL), secret scanning with push protection, Dependabot security updates,
OSV scanning, pinned actions, least-privilege workflow tokens and OpenSSF Scorecard run on this
repository. The app-side controls (SQLCipher, Keystore/Keychain, certificate pinning, request
signing, app lock, screen shield, signed mini-apps) are described in the
[README](README.md#security) and the
[MASVS review](doc/checklists/MASVS_REVIEW.md).
