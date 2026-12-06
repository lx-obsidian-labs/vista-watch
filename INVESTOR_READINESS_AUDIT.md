# Vista Watch — Investor Readiness Engineering Register

**Working branch:** `investor-readiness/development`  
**Baseline:** `ios/native-preview-1.0.11`  
**Purpose:** Track engineering work required to make the independently developed Vista Watch repository credible for technical due diligence. This is an engineering register, not an investment offer or a claim of completed certification.

## Current verified repository facts

- Native Android application using Kotlin, Jetpack Compose, MVVM, Hilt, Room, DataStore, Retrofit/OkHttp and Media3/ExoPlayer.
- Phone, tablet and Android TV/Google TV experiences are represented in the source tree.
- Repository includes an AI assistant backed by a Cloudflare Worker, playback recovery, watchlist/history, notifications, analytics, offline data, and release/deployment documentation.
- The current Gradle source configuration reports Android version **1.0.13**, version code **20**.
- The README describes public Android release **1.0.12**, version code **19**.
- The build report's latest dated verification describes **1.0.11**, version code **18**. These are different kinds of records and must not be presented as one verified current release.
- The repository default branch is named `ios/native-preview-1.0.11`, which is confusing for the current Android application and should be rationalised only through a deliberate branch migration.

## Confirmed engineering issues from source inspection

### P0 — credential and trust boundaries

1. `TMDB_API_KEY`, `TMDB_ACCESS_TOKEN`, `WATCHMODE_API_KEY` and other provider values are compiled into Android `BuildConfig`. Values shipped in an APK must be treated as extractable, even when sourced from ignored local files.
2. The first-party analytics client sends `VISTA_ANALYTICS_KEY` in an HTTP header from the Android app. A shared client-embedded key is not a secret and cannot authenticate a trusted client by itself.
3. NVIDIA credentials are documented as Cloudflare Worker secrets rather than Android constants; preserve this server-side boundary.
4. Git ignore rules prevent future accidental additions but do not prove that earlier commits contain no credentials. History scanning and key rotation are separate required checks.

**Required work:** inventory every provider and endpoint; distinguish public identifiers from privileged credentials; move privileged calls behind authenticated, rate-limited server endpoints where provider terms permit; rotate any exposed credentials; add server-side abuse controls; and scan repository history before claiming the codebase is clean.

### P1 — theme correctness and UI consistency

- `Theme.kt` defines Dark, Light, OLED and System color schemes plus a `ThemeColors` helper.
- Home and Settings previously applied the fixed dark `Background` value to their root surfaces, which could produce an incorrect surface when Light or System-Light is selected.
- The working branch now uses `ThemeColors.background` for the Home root, Home assistant sheet and Settings root.
- This is a targeted correction, not a full theme audit. Many child components still use fixed palette constants; all screens need a systematic theme and contrast pass.

**Required work:** unify surface/text colors through the theme system, preserve Vista's cinematic charcoal/black and red-accent identity, and test Dark/Light/OLED/System modes across phone, tablet and TV.

### P1 — release and evidence consistency

- Gradle source configuration says 1.0.13 / code 20.
- README release statement says 1.0.12 / code 19.
- BUILD_REPORT's latest dated verification says 1.0.11 / code 18.
- Historical build evidence must remain labelled historical. Do not claim the current 1.0.13 source has been built, signed, tested or published until fresh evidence is attached.

**Required work:** create a single release status source of truth; record commit SHA, version name/code, build environment, test results, signing-certificate fingerprint, APK SHA-256, publication URLs and device test status for every release.

## Product and platform verification register

| Area | Required verification |
|---|---|
| Home / discovery / search | Loading, pagination, empty, offline, retry, image loading, accessibility and state restoration |
| Details / cast / recommendations | Metadata provenance, missing fields, season/episode navigation, attribution and stale data |
| Player | Required headers/DRM, expiry, source authorization, retry budget, playback position restoration, audio focus, subtitles and network changes |
| Downloads / offline | Real download capability and permissions, durable storage, interrupted transfers, expiry and offline playback; do not describe planned functionality as shipped |
| AI assistant / voice | Authentication, server-side tool validation, profile isolation, cancellation, permission state, grounded responses and rate limiting |
| Watchlist / history / profiles | Database migrations, profile isolation, backup/restore and upgrade preservation |
| Notifications | Permission denial, channel settings, token rotation, topic subscriptions and truthful delivery status |
| Android TV | D-pad focus order, focus restoration, overscan/insets, remote controls, voice search and large-screen layouts |
| Analytics / privacy | Consent defaults, opt-out enforcement, data minimisation, retention, endpoint abuse controls and privacy disclosures |
| Release / updates | Signed upgrade path, rollback plan, integrity verification, minimum supported OS and update failure handling |

## Commercial and licensing diligence

- The owner has reported receiving a **$149/month TMDB commercial licensing quote**. Treat this as a reported quote only until the written offer, scope and agreement are reviewed.
- Confirm permitted commercial use, platforms, territories, attribution, cache/retention rules, request limits, sublicensing, pricing changes and termination terms in writing.
- Review the terms and authorisations for every additional metadata, availability, trailer, artwork and playback/embed source. Public accessibility does not itself establish commercial redistribution rights.
- Record all open-source dependencies and their licenses. Keep third-party trademarks and content ownership distinct from Vista Watch and LX Obsidian Labs ownership.

## Execution sequence

1. **Security and provenance:** credential inventory, history scan, key rotation plan, API trust boundaries and dependency/license inventory.
2. **Functional baseline:** run clean debug/release builds, unit/instrumentation tests, lint, migration tests and supported-device smoke tests; attach logs and artifacts.
3. **UI/UX:** theme consistency, responsive layouts, loading/error/empty states, accessibility, navigation and Android TV focus behavior.
4. **Feature reliability:** playback, downloads, AI/voice, notifications, data migration, offline behavior and analytics consent.
5. **Due-diligence package:** architecture diagram, feature matrix, known limitations, release evidence, license register, security findings and roadmap.

## Acceptance standard

No feature is marked complete merely because a screen exists. A feature is complete only when its underlying behavior is implemented, its failure states are handled, tests or device evidence exist, and documentation matches the shipped build. No changes from this branch should be merged into the user's stable branch until reviewed and accepted.
