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

- [ ] Upgrade `compileSdk`/`targetSdk` 34 → 36 and install SDK 36 locally;
      fix Android 15+ edge-to-edge behavior (system-bar insets on Main/Reader/
      Sources/Settings). Predictive back is already enabled
      (`android:enableOnBackInvokedCallback` in the manifest).
- [ ] Build the release bundle: `./gradlew bundleRelease` →
      `app-release.aab`. Sign with the git-ignored `signing.properties`
      keystore as the *upload* key under Play App Signing; back that keystore
      up privately (never commit it).
- [ ] Privacy policy page (GitHub Pages from this repo) matching actual
      behavior: no accounts/analytics/ads; data stored on-device; feed
      requests go to publishers, and article URLs may go to r.jina.ai only as
      an extraction fallback. Draft matching Play Data safety answers.
      Manifest permissions are already minimal (INTERNET, ACCESS_NETWORK_STATE,
      POST_NOTIFICATIONS, RECEIVE_BOOT_COMPLETED).
- [ ] Store assets: 512×512 icon exported from the adaptive vector,
      1024×500 feature graphic, short/full descriptions, category
      "News & Magazines", contact email, website = GitHub repo.

### Phase 3 — Play Console sequence

- [ ] Create the app (package name `com.pulsenews.reader` is permanent;
      app name "Pulse News", free app).
- [ ] Upload the AAB to Internal testing for a quick sanity check.
- [ ] Promote to Closed testing, invite testers, and keep ≥12 opted in for
      14 continuous days.
- [ ] Complete declarations: content-rating questionnaire, target audience
      (not directed at children), "Contains ads: No", app access (no login
      needed), and the Data safety section.
- [ ] Apply for production access, pass Google review, then release with a
      staged rollout (e.g. 20% → 100%).

### Ongoing after launch

- [ ] Keep `targetSdk` current each August when Play raises the minimum;
      bump `versionCode` for every release.
- [ ] Monitor Android vitals/crash reports and reply to user reviews.
- [ ] Add instrumentation/UI tests for the main feed, reader, sources, settings,
      and theme/configuration flows.
- [ ] Expand unit coverage for `SettingsStore`, `PulseDb`, refresh concurrency,
      notification behavior, theme changes, and configuration changes.
- [ ] Add database migration tests for each supported schema upgrade.
- [ ] Replace silent exception handling in feed refresh, article extraction,
      persistence, and background jobs with privacy-safe diagnostics.
- [ ] Fix read-statistics behavior for existing read IDs, and ensure multi-day
      gaps reset intermediate history days correctly.
- [ ] Centralize mutable settings persistence behind one coroutine/persistence
      layer instead of direct `SharedPreferences` writes.
- [ ] Move to a Gradle version catalog and add dependency locking so Android,
      Kotlin, OkHttp, Glide, Material, and test dependency versions are
      reproducible.
- [ ] Reduce lifecycle-bound UI complexity by extracting or migrating large
      `MainActivity` and `SourcesActivity` implementations into smaller view,
      adapter, or Compose components.
- [ ] Expand release automation to lint, unit tests, debug/release builds,
      `bundleRelease`, and AAB verification.
- [ ] Add a CI matrix for JDK 17 and Android API/SDK compatibility, including
      Android 15 and Android 16 behavior.
- [ ] Capture Play screenshots and preview the app across compact, default,
      tablet, RTL, dark, OLED, and high text-scale configurations.
