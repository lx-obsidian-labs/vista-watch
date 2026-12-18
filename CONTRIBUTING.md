# Contributing to Vista Watch

## Before changing code

1. Read `README.md`, `RELEASE_GOVERNANCE.md`, and the relevant subsystem documentation.
2. Confirm the target branch and inspect recent commits before creating a branch.
3. Keep changes focused and avoid unrelated formatting or generated-file churn.
4. Do not change the production version, signing configuration, update manifest, release artifacts, or deployment settings as part of ordinary maintenance.

## Branch and pull request practice

- Use a short, descriptive branch name such as `fix/playback-recovery` or `docs/security-policy`.
- Use conventional, specific commit messages: `fix(player): handle expired stream source`.
- Open a pull request against the agreed maintenance branch.
- Explain the user-visible impact, implementation, risk, tests, and rollback approach.
- Do not merge or publish a release without the repository owner's explicit authorization.

## Engineering standards

- Preserve existing architecture and established naming conventions.
- Prefer small, testable changes with clear ownership of state and lifecycle.
- Add or update unit tests for policy, parsing, repository, and state changes.
- Add instrumentation tests when behavior depends on Android framework, Room migrations, Compose UI, or device integration.
- Treat network responses, external URLs, embedded web content, and provider metadata as untrusted input.
- Handle cancellation, retries, timeouts, offline states, and lifecycle transitions explicitly.
- Never log credentials, authentication tokens, private user data, or full sensitive request/response bodies.
- Keep provider secrets server-side; client-side keys must be treated as extractable.
- Preserve accessibility, remote-control focus behavior, and Android TV navigation when changing shared UI.

## Local validation

Use JDK 17 and the repository Gradle wrapper.

```bash
./gradlew --no-daemon :app:testDebugUnitTest
./gradlew --no-daemon :app:lintDebug
./gradlew --no-daemon :app:assembleDebug
```

For backend changes, use the committed lockfile and validate reproducible installs with `npm ci`. The lockfile repair restores the missing `semver` entry required by `sharp`; CI now runs the same clean-install command before backend tests. Do not use `npm install` as a substitute for lockfile validation.

```bash
cd backend
npm ci --ignore-scripts --no-audit --no-fund
npm test
```

The lockfile change is accepted only when the CI `npm ci` job passes on the exact PR head.

On Windows, use `gradlew.bat` instead of `./gradlew`.

CI debug APKs are test artifacts only. They are not signed production releases and must not be distributed as updates.

## Pull request checklist

- [ ] Scope and behavior are explained.
- [ ] Tests added or updated where appropriate.
- [ ] Android lint and relevant test suites pass.
- [ ] No secrets, credentials, personal data, or generated build outputs are included.
- [ ] Android version remains 1.0.12 / versionCode 19.
- [ ] Production update manifest and release artifacts are untouched.
- [ ] Documentation reflects actual implementation and verification.
