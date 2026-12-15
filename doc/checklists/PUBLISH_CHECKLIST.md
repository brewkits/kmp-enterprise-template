# Public release readiness checklist

Use this checklist for a public source release. Check an item only after recording evidence
for the exact commit being released. This checklist does not certify an application built from
the template for production use.

## Repository and licensing

- [ ] The release commit and target branch are identified; the working tree is clean.
- [ ] Public branches and tags contain only reviewed history. Removed files and large blobs are
  absent from reachable Git objects, not only from the current tree.
- [ ] No credentials, signing material, personal data, private endpoints or local machine paths
  are present in tracked files, Git history, release artifacts or CI logs.
- [ ] `LICENSE`, `NOTICE` and third-party license files cover the code and assets being shipped.
- [ ] README, contribution, security-reporting and code-of-conduct links resolve.
- [ ] Product and security claims in documentation match the implementation and have current
  evidence. Historical reviews are labeled with their date and scope.

## Build and quality gates

- [ ] Required GitHub Actions checks pass on the release commit.
- [ ] `./scripts/check.sh` passes from a clean checkout with documented prerequisites.
- [ ] Android release build completes with the documented environment and signing setup.
- [ ] iOS build and tests complete on a supported Xcode/macOS runner.
- [ ] Dependency and vulnerability reports are reviewed; accepted exceptions have an owner and
  expiry or review date.
- [ ] Generated API dumps and dependency baselines are current where applicable.

## Release operations

- [ ] Version, changelog and release notes describe the shipped changes accurately.
- [ ] Required secrets and signing credentials are configured outside the repository and are
  least-privilege.
- [ ] Rollback, incident contact and artifact retention procedures are documented for the
  publishing service in use.
- [ ] A maintainer reviews and approves the final release evidence.

## Evidence

| Item | Value |
|---|---|
| Commit | |
| Release/tag | |
| CI run | |
| Android artifact/report | |
| iOS artifact/report | |
| Reviewer and date | |
