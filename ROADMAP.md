# Pulse News Roadmap

## Publish on Google Play

Context (Dec 2026 rules): new apps must target Android 16 (API 36) or higher
(required since Aug 31, 2026), releases are uploaded as Android App Bundles
(`.aab`), and new *personal* developer accounts must run a closed test with at
least 12 opted-in testers for 14 continuous days before production access.

### Phase 1 — Accounts & people (owner only; start early, these take longest)

- [ ] Create a Play Console account (one-time $25 fee) and complete identity
      verification (government ID + address check; can take days).
- [ ] Recruit 15–20 closed testers (buffer above the 12 minimum; each needs a
      Google account and must tap the opt-in link). Their emails go into the
      Console tester list.
- [ ] Capture phone screenshots on a device (4–6 portrait shots).

### Phase 2 — Code & assets (in this repo)

- [x] Upgrade `compileSdk`/`targetSdk` 34 → 36 and install SDK 36 locally;
      fix Android 15+ edge-to-edge behavior (system-bar insets on Main/Reader/
      Sources/Settings). Predictive back is already enabled
      (`android:enableOnBackInvokedCallback` in the manifest).
- [x] Add release bundle build support: `./gradlew bundleRelease` →
      `app-release.aab`; CI signs with the git-ignored `signing.properties`
      keystore secrets as the *upload* key under Play App Signing and publishes
      the AAB. Owner: back the keystore up privately (never commit it).
- [x] Privacy policy page (`docs/privacy.html`, ready for GitHub Pages)
      matching actual behavior: no accounts/analytics/ads; data stored
      on-device; feed requests go to publishers, and article URLs may go to
      r.jina.ai only as an extraction fallback. Draft matching Play Data
      safety answers is in `docs/data-safety.md`. If the Firestore sync
      workstream (below) ships before submission, its optional cloud sync
      supersedes the "no accounts / on-device only" answers. Manifest
      permissions remain minimal (INTERNET, ACCESS_NETWORK_STATE,
      POST_NOTIFICATIONS, RECEIVE_BOOT_COMPLETED). Owner: enable Pages in
      repository settings.
- [x] Store assets: 512×512 icon exported from the adaptive vector
      (`store/icon-512.png`), 1024×500 feature graphic
      (`store/feature-graphic-1024x500.png`), short/full descriptions,
      category "News & Magazines", contact email, website = GitHub repo
      (`store/listing.md`).

### Phase 3 — Play Console sequence (owner only)

- [ ] Create the app (package name `com.pulsenews.reader` is permanent;
      app name "Pulse News", free app).
- [ ] Upload the AAB to Internal testing for a quick sanity check.
- [ ] Promote to Closed testing, invite testers, and keep ≥12 opted in for
      14 continuous days.
- [ ] Complete declarations: content-rating questionnaire, target audience
      (not directed at children), "Contains ads: No", app access (no login
      needed today; revisit if Firestore sync adds sign-in), and the Data
      safety section.
- [ ] Apply for production access, pass Google review, then release with a
      staged rollout (e.g. 20% → 100%).

### Ongoing after launch (owner/ongoing)

- [ ] Keep `targetSdk` current each August when Play raises the minimum.
      Version bumps, tags and GitHub Releases are automated by CI
      (`android-release.yml` bumps `versionCode`/`versionName` when the pushed
      version already has a tag); every push to `main` triggers a release.
- [ ] Monitor Android vitals/crash reports and reply to user reviews.
- [x] Add instrumentation/UI tests for the main feed, reader, sources, settings,
      theme/configuration flows, and real SQLite upgrades (`app/src/androidTest/...`),
      executed on CI Android 15/16 emulators.
- [x] Expand unit coverage for `SettingsStore`, `PulseDb` schema/migrations,
      refresh concurrency, notification behavior, theme changes, and
      configuration changes (focused consolidated suites under `app/src/test`).
- [x] Add database migration tests for each supported schema upgrade (v1→v2,
      v2→v3, and fresh v3, running the production SQL on pure-JVM SQLite).
- [x] Replace silent exception handling in feed refresh, article extraction,
      persistence, and background jobs with privacy-safe diagnostics.
- [x] Fix read-statistics behavior for existing read IDs, and ensure multi-day
      gaps reset intermediate history days correctly.
- [x] Centralize mutable settings persistence behind one coroutine/persistence
      layer instead of direct `SharedPreferences` writes.
- [x] Move to a Gradle version catalog (`gradle/libs.versions.toml`) and add
      dependency locking (`app/gradle.lockfile`, `settings-gradle.lockfile`).
- [x] Reduce lifecycle-bound UI complexity by extracting controller/component
      classes (`FeedChipController`, `FeedPullUpController`, `StoryActionMenu`,
      `SourceRowController`) and shared inset handling from Main/Sources.
- [x] Expand release automation to lint, unit tests, debug/release builds,
      `bundleRelease`, APK signature verification, and AAB verification.
- [x] Add a CI matrix for JDK 17 and Android API/SDK compatibility, including
      Android 15 (API 35) and Android 16 (API 36) compile/target behavior.
- [x] Preview the app across compact, default, tablet, RTL, dark, OLED, and
      high text-scale configurations (`ConfigurationPreviewTest`), plus an
      optional device screenshot helper (`ScreenshotCaptureTest`).
- [ ] Capture the final 4–6 Play listing phone screenshots on a real device
      (owner only; see `store/listing.md` and `docs/screenshots-and-previews.md`).

## Cloud sync — Firestore (planned, separate Firebase project)

Backend data store for **Pulse News only**, in its own Firebase project (not
shared with Meeting Notes) so the Firestore free quota — 50,000 reads /
20,000 writes / 20,000 deletes per day, 1 GiB stored, 10 GiB/month egress on
one database per project — is not shared between apps. Local-first: `PulseDb`
and `SettingsStore` stay the source of truth; Firestore is optional backup /
cross-device sync on top. Start on Spark (free, hard-capped); move to Blaze
with budget alerts only when needed.

### Phase 1 — Firebase console (no code)

- [ ] Create the dedicated Firebase project (e.g. `pulse-news-android`,
      Spark plan).
- [ ] Register Android apps: release `com.pulsenews.reader` and debug
      `com.pulsenews.reader.debug` (debug builds add `applicationIdSuffix
      '.debug'`, `app/build.gradle`).
- [ ] Add SHA-1 + SHA-256 fingerprints for the debug and release keys
      (needed for Google Sign-In and App Check Play Integrity).
- [ ] Create the Firestore database: Standard edition, Native mode, location
      `asia-south1` (Mumbai; permanent), production mode.
- [ ] Enable Authentication: Anonymous first; add Google Sign-In only if
      cross-device sync is wanted.
- [ ] Enable App Check (Play Integrity for release; debug provider for debug
      builds) and enforce it after testing.
- [ ] Security rules: deny-by-default, per-user `users/{uid}/...` subtree,
      field validation; rules tests against the Firebase Emulator Suite.

### Phase 2 — Build & CI wiring

- [ ] Add the `com.google.gms.google-services` plugin to root `build.gradle`
      and `app/build.gradle`; add the Firebase BOM plus `firebase-firestore`,
      `firebase-auth`, `firebase-appcheck-playintegrity`,
      `debugImplementation firebase-appcheck-debug`.
- [ ] Add R8 keep rules (`@Keep` or `-keep`) for Firestore DTO classes in
      `app/proguard-rules.pro`.
- [ ] Git-ignore `app/google-services.json`; store it as the repo secret
      `GOOGLE_SERVICES_JSON_B64`.
- [ ] In `.github/workflows/android-release.yml`, decode
      `GOOGLE_SERVICES_JSON_B64` into `app/google-services.json` before
      `Test and build signed release`. Existing version bump / tag / GitHub
      Release steps stay unchanged.

### Phase 3 — Sync layer (local-first)

- [ ] Add `data/sync/`: Firestore DTOs, local↔remote mappers, `SyncRepository`;
      wire into `AppGraph` (`AppGraph.kt`).
- [ ] Sync only user state: enabled sources, saved stories, source priorities,
      mutes, watches, custom feeds, read history, app settings. Never sync the
      feed cache or article bodies (re-fetchable; would burn read quota).
- [ ] Firestore layout: `users/{uid}/settings/profile`,
      `users/{uid}/saved/{storyId}`, plus per-list docs as needed.
- [ ] Incremental pulls (`updatedAt > lastSyncAt`), `updatedAt` timestamps and
      tombstones (`deletedAt`) for deletes; set-union merges for `readIds`,
      `mutes`, `saved`; last-write-wins for scalar settings; `schemaVersion`
      field.
- [ ] Sync triggers: app start, after local edits, periodic WorkManager
      (`RefreshJobService` or a new SyncWorker); batched writes (≤500 ops);
      no long-lived background listeners.
- [ ] Auth UX: silent anonymous sign-in first; optional Google Sign-In;
      sign-out and account-deletion path.

### Phase 4 — Privacy & Play compliance

- [ ] Update privacy policy, `README.md` and the Play Data safety answers for
      optional cloud sync/accounts (supersedes the on-device-only statements).
- [ ] Keep App Check enforced and rules tested before turning sync on for all
      users; ship behind a feature flag that can disable sync without a
      rollback release.

### Phase 5 — Verify & ship

- [ ] Emulator tests for rules + sync; offline, conflict and retry tests.
- [ ] Watch Firestore usage against the Spark free tier (50k reads / 20k
      writes per day, 1 GiB stored); enable Blaze + budget alerts only if
      exceeded. Cost check: incremental sync ≈ a handful of docs per device per
      sync, comfortably inside the free tier for a small user base.
