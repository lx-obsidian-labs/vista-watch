# Vista Watch Release Governance

## Current production baseline

| Property | Pinned value |
|---|---|
| Android version name | `1.0.12` |
| Android version code | `19` |
| Release channel | Existing production release |
| Public update manifest | Existing manifest; no changes in maintenance work |

The Android maintenance configuration in `app/build.gradle.kts` must remain at versionName `1.0.12` and versionCode `19`. CI enforces this baseline. Maintenance changes must not create, build, publish, announce, or deploy a new application version.

## Protected production surfaces

Unless the repository owner explicitly authorizes a release operation, do not modify:

- The public `vista-version.json` update manifest or its download URL, hash, size, mandatory flag, or changelog.
- The existing signed production APK, signing certificate, keystore, or production download route.
- GitHub Releases, website download pages, Cloudflare production deployments, or update endpoints.
- Android versionName/versionCode or release tags.

Do not replace a production APK with a debug or unsigned artifact. CI artifacts are temporary engineering evidence only.

## Maintenance workflow

1. Work on a dedicated branch from the intended maintenance baseline.
2. Keep changes scoped; preserve the current production experience and data.
3. Run relevant unit tests, lint, backend tests, and build checks through CI.
4. Review the complete diff for secrets, signing changes, version changes, manifest edits, and unrelated generated files.
5. Open a pull request with test evidence and rollback notes.
6. Merge only after explicit authorization and review of all required checks.

## Release authorization gates

A release is a separate, explicitly authorized activity. Before any release work, confirm:

- The owner has explicitly requested a version/release operation.
- The intended version and version code are approved.
- The production signing identity is available and verified.
- The release artifact is built from the reviewed commit.
- Package ID, version metadata, signing certificate, SHA-256, and artifact size are independently verified.
- Device smoke tests pass on supported phone and Android TV targets.
- The public update manifest and website download target are reviewed together.
- A rollback/recovery path is documented.

A successful debug CI job does not satisfy release gates. Never infer release authorization from “continue”, “enhance”, a merged pull request, or a green workflow.

## Source-of-truth caution

This repository contains Android and native iOS work on branches with different histories and scopes. A branch name or README statement is not proof that a signed production artifact exists. Verify the exact commit, workflow run, artifact type, signing status, and live manifest before making operational claims.
