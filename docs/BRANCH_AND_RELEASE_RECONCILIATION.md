# Branch and release reconciliation

Audit date: 2026-12-18  
Repository: `lx-obsidian-labs/vista-watch`  
Scope: Git branch topology, Android/iOS source indicators, release documentation and CI workflow placement. This is a read-only audit plus governance guidance; no application source, release artifact, tag, deployment or repository default-branch setting was changed.

## Executive finding

The repository is not in a safe state for an automatic default-branch switch or branch deletion. The default branch, `ios/native-preview-1.0.11`, contains current Android development version metadata (1.0.13 / versionCode 20), but its name implies an iOS-only preview. The separate `investor-readiness/development` branch contains the Android CI workflow and a newer development history. These two branches have diverged and must be reconciled through a reviewed merge, not a force push or blind fast-forward.

The `master` branch is substantially stale: its Android Gradle configuration remains at 1.0.9 / versionCode 16, while the current changelog identifies 1.0.12 / versionCode 19 as the published Android release and 1.0.13 / versionCode 20 as development work.

## Verified branch inventory

| Branch | Observed state | Recommendation |
|---|---|---|
| `ios/native-preview-1.0.11` (default) | Current default. Android Gradle metadata is 1.0.13 / 20. Contains the iOS workflow and current README status note. | Keep intact during reconciliation; do not treat its name as proof that it is iOS-only. |
| `investor-readiness/development` | Android Gradle file matches the default branch's 1.0.13 / 20 file. Contains `.github/workflows/android-ci.yml` and the iOS workflow. | Candidate integration branch for review; not yet approved as the new default. |
| `master` | README, changelog, deployment runbook and Gradle version metadata describe Vista Cinema 1.0.9 / 16. | Do not use for current Android release work. Preserve history until external references are checked. |
| `release/vista-1.0.9` | Listed in branch search, but expected README/changelog/runbook paths could not be retrieved through the repository Contents API during this audit. | Inspect the ref directly before any cleanup; do not delete based on this audit. |

### Commit graph comparison

GitHub's compare endpoint reported:

- `master...investor-readiness/development`: development is **85 commits ahead, 0 behind**; the comparison spans 300 changed files.
- `ios/native-preview-1.0.11...investor-readiness/development`: development is **78 commits ahead and 3 behind** at the latest comparison; the comparison reports 42 changed files. This is a divergent history, not a clean fast-forward.
- `master...ios/native-preview-1.0.11`: default is **8 commits ahead, 0 behind**.

The default and development branches currently return the same blob SHA for `app/build.gradle.kts` (`028d9021485a8c31de22118131400df70ba21afc`), which declares `versionName = "1.0.13"` and `versionCode = 20`. That single matching file does not prove the complete application trees are identical.

## Release truth and documentation drift

The current `CHANGELOG.md` on the default and development branches records:

- Android 1.0.12 / versionCode 19 as published on 2026-11-17.
- Android 1.0.13 / versionCode 20 as in development, not a public release.

The following documentation is behind that release record:

- `DEPLOYMENT.md` still says last verified November 15, 2026, describes 1.0.11 as deployed, and retains a current-status table and package instructions for 1.0.9 / versionCode 16.
- `BUILD_REPORT.md` still labels 1.0.11 / 18 as its latest verification.
- `docs/PUBLIC_RELEASE_1_0_11.md` is a historical publication record, not evidence for the later 1.0.12 release.
- `ios/README.md` describes a native SwiftUI preview with explicit Android parity gaps. It must not be presented as feature parity with Android.
- The iOS device artifacts described in the documentation are unsigned. They require Apple signing and provisioning before normal iPhone installation.

Do not erase these historical records. Add a current release record with actual artifact hashes, signer identity, public manifest response, website deployment and CI evidence when those facts are re-verified.

## CI workflow placement

- `.github/workflows/android-ci.yml` exists on `investor-readiness/development`; it runs Android unit tests, lint, debug APK assembly and backend Node tests on relevant path changes.
- The Android workflow file was not present on the current default branch during this audit.
- `.github/workflows/vista-ios.yml` exists on both the default and development branches. It builds/tests the SwiftUI app on macOS and packages simulator/device-unsigned outputs.
- No push-triggered workflow runs were returned for the inspected commits `83093f0`, `2ef3640` or `173c062`. This is **not verified CI success**. Confirm current branch-head runs after reconciliation.

## Draft review request

A draft pull request has been opened for review: [#1 — Reconcile Android development branch with iOS preview default](https://github.com/lx-obsidian-labs/vista-watch/pull/1). GitHub currently reports it as **not mergeable**. The draft is intentionally not merged. Resolve the reported mergeability issue and complete the review/checks before considering any integration.

## Safe reconciliation plan

### Phase 1 — freeze release-sensitive changes

1. Do not change the repository default branch, delete branches, force-push, rewrite history or publish a new APK as part of the branch cleanup.
2. Treat Android 1.0.12 / 19 as the documented public release and 1.0.13 / 20 as development until the live update manifest and public APK are independently checked.
3. Preserve the signed production keystore and signing identity; never move, regenerate or expose signing material during branch work.

### Phase 2 — establish the integration candidate

1. Use `investor-readiness/development` as the initial integration candidate because it contains the Android CI workflow and the current Android development metadata.
2. Compare its full tree against `ios/native-preview-1.0.11`, paying particular attention to the 42 changed paths and the one commit unique to the default branch.
3. Review the unique default-branch commit and retain its README corrections. Do not assume the candidate branch already includes them.
4. Resolve the divergence with a normal merge commit or a reviewed pull request. Do not force-push either branch.

### Phase 3 — verify before changing the default

Required checks on the proposed canonical branch:

- Android unit tests, Android lint and debug APK assembly pass.
- Backend Node tests pass.
- iOS simulator build and XCTest pass.
- Release configuration is inspected without exposing signing credentials.
- The public update manifest, signed Android APK versionCode/versionName, APK SHA-256 and signing certificate are mutually consistent.
- The website download page and release notes identify Vista Watch and the same published version.
- iOS simulator, unsigned device archive and signed distributable are clearly distinguished.
- All workflow runs are linked from the current build report.

A successful debug CI build is not proof of a signed production release or a successful live deployment.

### Phase 4 — normalize branch naming

After Phase 3 is complete and the owner approves the change:

1. Select one canonical long-lived branch name (`main` is recommended for new work).
2. Make that branch the GitHub default only after the reviewed merge and required checks.
3. Update README, deployment instructions, badges, workflow references, website automation and any release scripts that name the old branch.
4. Keep `master` and preview branches until references and deployment dependencies are confirmed; archive or delete only after explicit review.

## Release documentation rules going forward

- `CHANGELOG.md` describes what is released versus what is still in development.
- `BUILD_REPORT.md` records dated builds, test results, artifact hashes and signing verification.
- `DEPLOYMENT.md` describes the current deployment procedure and links to immutable historical release records.
- A release is public only when the actual signed artifact and live update manifest have been verified.
- A workflow definition is not a passing workflow run. Record run URLs and exact commit SHAs.
- Android and iOS release status must be reported separately.

## Audit limitations

This audit used repository metadata, branch comparisons and selected files. It did not check out and build the full repository, run Android/iOS tests, inspect release binaries, query the live update manifest, verify production CDN bytes, or inspect GitHub repository settings for changing the default branch. No claim of those checks is made here.
