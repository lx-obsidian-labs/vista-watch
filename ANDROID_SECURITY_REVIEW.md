# Android Security Review — Maintenance Baseline

**Review scope:** static review of the Android manifest, Gradle configuration, network security configuration, backup rules, FileProvider paths, ProGuard rules, and repository ignore rules on the maintenance branch.

**Version boundary:** this review does not authorize an application release. Vista Watch remains **1.0.12 / versionCode 19**. Findings below are maintenance work items; no production APK, update manifest, signing material, release tag, or deployment is changed by this document.

## Executive summary

The repository already has several sound controls: cleartext traffic is denied globally, system certificate trust is used, internal services and FileProvider are not exported, and local environment/keystore files are ignored by Git.

The most important remaining risk is client-side credential handling. Values injected into Android `BuildConfig` are recoverable from a distributed APK and must not be treated as secrets.

## Findings

### A-01 — Credentials compiled into the Android client

**Severity: High when the value grants privileged or billable access; otherwise Medium.**

Evidence: `app/build.gradle.kts` reads `TMDB_API_KEY`, `TMDB_ACCESS_TOKEN`, `WATCHMODE_API_KEY`, `BACKUP_MOVIES_API_KEY`, and `VISTA_ANALYTICS_KEY`, then writes several of them into generated `BuildConfig` constants.

BuildConfig values are packaged into the application and can be extracted. Obfuscation does not make them secret. A client-side analytics key is also not a reliable authentication boundary because every app installation shares the same value.

**Required follow-up:**
1. Classify each key by provider permissions, quota/billing exposure, and whether it can access private account or administrative data.
2. Treat all shipped values as public; rotate any value that was intended to be confidential.
3. Move privileged provider calls and analytics authorization to a server-side endpoint using Cloudflare Worker Secrets and server-side validation.
4. Keep only public identifiers or restricted client keys in the Android app, with provider-side package/signature and quota restrictions where supported.
5. Add tests proving the client cannot call privileged endpoints without server-side authorization.

Do not perform this migration as an incidental maintenance edit: it changes runtime architecture and requires a separately tested implementation plan.

### A-02 — Android cloud backup includes application preferences and databases

**Severity: Medium; confirm data classification before changing policy.**

Evidence: the manifest sets `android:allowBackup="true"` and references `@xml/backup_rules` and `@xml/data_extraction_rules`. The legacy backup rules include all shared preferences and databases except explicitly excluded files and ExoPlayer databases.

This may be appropriate for restoring watchlists and history, but it also means future preferences or database tables can be backed up unless explicitly excluded. Review whether authentication state, identifiers, provider state, or other sensitive data can enter those stores.

**Required follow-up:**
- Inventory persisted preferences and database columns, including future migration paths.
- Exclude credentials, tokens, device identifiers that should not migrate, and other sensitive state from cloud backup and device transfer.
- Keep backup enabled only if the product's restore behavior is intentional and documented.
- Add a backup-policy test or release checklist item when storage schemas change.

Do not disable backup blindly: that could remove expected user restore behavior.

### A-03 — FileProvider exposes broad app-private path roots through granted URIs

**Severity: Low to Medium; validate URI construction and grants.**

Evidence: `app/src/main/res/xml/file_paths.xml` maps the full external-files, cache, and internal-files roots. The provider itself is correctly marked `android:exported="false"` and uses temporary URI grants.

The non-exported provider is a good baseline, but broad roots increase the impact of an unsafe URI-sharing call elsewhere in the app.

**Required follow-up:**
- Search all `FileProvider.getUriForFile` and `FLAG_GRANT_*` call sites.
- Confirm only intended download/export files are shared.
- Narrow XML paths to dedicated subdirectories where feasible.
- Add tests for path traversal and unintended file sharing.

### A-04 — Permission and exported-component inventory

**Severity: Informational; periodic review required.**

The manifest declares Internet, network-state, foreground data-sync service, microphone, wake-lock, package-install request, and notification permissions. The main phone and TV launcher activities are exported for their launcher intent filters. Internal download and messaging services and the FileProvider are non-exported.

**Required follow-up:**
- Confirm microphone access is requested only when voice input is invoked and is not active in the background without a clear user action.
- Keep package-install permission limited to the documented in-app update flow and ensure installation always requires Android's user confirmation.
- Review every future exported component for narrow intent filters and input validation.
- Remove permissions only after confirming their associated product features are not required.

## Existing controls observed

- `network_security_config.xml` denies cleartext traffic globally and trusts system certificates only.
- The manifest references the network security configuration.
- FileProvider is non-exported and grants URI access explicitly.
- `.gitignore` excludes environment files, Gradle properties, keystores, signing properties, Firebase service-account files, and common secret files.
- ProGuard rules retain reflective Gson/Retrofit model types. Release minification remains disabled due to the documented catalog regression; changing that requires independent runtime regression testing.


### A-05 — Update download redirects are not independently constrained

**Severity: Medium; integrity verification reduces, but does not remove, the risk.**

Evidence: `InAppUpdateManager` validates that the manifest's initial APK URL uses HTTPS and the exact `lxobsidianportal.co.za` host. Its manifest-fetching OkHttp client follows redirects, and the APK itself is handed to Android `DownloadManager`, which may follow HTTP redirects. The downloaded file is checked against the manifest SHA-256 and expected size before installation, which is an important integrity control.

The initial-host check does not prove that every redirect destination remains on the approved origin. A compromised redirect target or unsafe redirect configuration could cause an unintended host to receive the download request. The manifest hash prevents a different APK from passing integrity verification unless the manifest/hash trust boundary is also compromised.

**Required follow-up:**
- Use a redirect policy that validates every redirect hop, or fetch the APK through a controlled server endpoint that does not redirect off-origin.
- Confirm the final response URL and HTTPS scheme before accepting the download.
- Preserve the existing SHA-256 and exact-size checks; add tests for redirect-to-untrusted-host, downgrade, malformed URL, and hash mismatch.
- Do not change the production manifest or current update behavior as part of this documentation-only review.

### A-06 — Direct media downloader accepts caller-provided URLs, headers and filenames

**Severity: Medium; actual exposure depends on the callers and source trust.**

Evidence: `LinkDownloader.downloadLink` parses the supplied URL without validating its scheme or host, forwards every caller-provided header, and accepts an optional `destinationFileName` without applying the same filename sanitization used for the default title-derived name. `downloadSource` forwards the `StreamSource` URL and headers directly.

The primary offline-download flow has additional upstream checks: `DownloadsViewModel` filters sources through `DownloadPolicy`, and `OfflineDownloads.enqueue` repeats that policy check before creating a download. `DownloadPolicy` currently requires an `https://` URL and blocks known embed-ad URLs; `OfflineDownloads.httpFactory` also limits forwarded headers to `User-Agent`, `Referer`, and `Origin`. This materially reduces exposure in that flow. However, `LinkDownloader` itself has no equivalent guard, and the full repository call-site search has not yet established whether it is reachable from active UI or legacy code. Treat this as a defense-in-depth finding pending call-site tracing, not evidence that the primary offline-download flow currently accepts arbitrary cleartext URLs. An unsafe caller of the helper could still provide an unexpected URL, forward sensitive headers, or supply a path-like filename.

**Required follow-up:**
- Trace every `LinkDownloader` call site and establish whether the helper is reachable from active UI or retained legacy code.
- Keep the existing `DownloadPolicy` validation in both source selection and `OfflineDownloads.enqueue`; add explicit unit tests for malformed URLs, non-HTTPS schemes, and redirect behavior where supported.
- Document the provenance/validation of `StreamSource.url` and its headers.
- Require HTTPS and reject URLs with user-info or malformed hosts.
- Allow only an explicit set of request headers and ensure credentials/cookies are scoped to the intended provider origin.
- Normalize the destination filename to a single safe path segment; reject separators, dot segments, control characters and empty names.
- Add unit tests for HTTP, malformed URLs, cross-origin sensitive headers, path traversal, and valid provider download URLs.

Do not add a blanket provider host allowlist without understanding the resolver's CDN model; the streaming providers legitimately use independent media hosts.

## Review limitations

This is a static configuration review, not a penetration test or complete source-code audit. It does not establish whether a credential has been abused, whether every network request is correctly authenticated, or whether every file-sharing call is safe. Source call-site review, dependency scanning, runtime testing, and a backup-data inventory remain necessary.

## Acceptance gates for follow-up work

- [ ] Inventory all BuildConfig values and classify each as public, restricted-client, or server-only.
- [ ] Confirm no privileged provider or first-party secret is relied upon as an APK secret.
- [ ] Review persisted data against backup and device-transfer rules.
- [ ] Review FileProvider call sites and narrow shared paths.
- [ ] Review microphone and package-install permission flows.
- [ ] Add regression tests for each remediated finding.
- [ ] Re-run Android unit tests, lint, and debug assembly.
- [ ] Verify Android version remains exactly 1.0.12 / versionCode 19.
- [ ] Keep production artifacts, manifest, signing identity, release tags, and deployments unchanged unless separately authorized.
