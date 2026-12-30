# Pulse News (Android)

Native Kotlin/Android version of the Pulse news reader: 222 direct RSS/Atom/JSON outlets across
world, India, Gujarat, tech, AI + computer science, economy, environment, auto + EV, personal
finance, health, business and science, plus opt-in entertainment, design and lifestyle feeds.
Includes image-rich world, Indian, AI, climate, health, business, science and food/design/culture
feeds. Cross-outlet clustering, an offline-first clean reader, triage gestures and watchlist
alerts. Gaming and sports feeds are intentionally excluded.

## Features

- **Feed**: hot/new ordering, 48-hour window, deduplication and cross-outlet clusters
  ("+N coverage"), category sections, unread/priority/saved filters, outlet filter, full-text
  search, four layouts (list, cards, magazine, compact), pull-to-refresh and automatic top-of-feed
  updates from manual or background refreshes. Refresh status is shown in the top bar only
  (rotating refresh icon while refreshing, displayed-story count when idle, tap the count to
  refresh); no on-screen spinner ever covers the feed.
- **Triage**: tap to read, swipe right to mark read/unread, swipe left to save, long-press for
  save / more-from-outlet / share, undo snackbars, saved-story badge and saved tab. Optional
  Feedly-style auto-read marks stories that scroll completely off the top in every category and
  layout, batched on scroll idle. Swipe gestures use clean row movement without colored underlays.
- **Reader**: local HTML article extraction (Jsoup) with r.jina.ai markdown fallback, offline
  article cache (latest 40 + saved), images/captions, headings, quotes, code blocks, video links,
  next-story navigation, text size S/M/L, sans/serif/mono, auto/paper/OLED themes, EinkBro support.
- **Highlights**: long-press any paragraph to highlight it and attach a note; notes persist in
  SQLite and can be copied to the clipboard.
- **Sources**: 222 validated feeds in the catalog with 103 enabled by default. Opt-in collections
  preserve a bounded default refresh load: 67 directory/entertainment/design/lifestyle feeds and
  49 long-form data, research and investigative publications (Our World in Data, ProPublica, ICIJ,
  Epoch AI, Musings on Markets, Fraunhofer Battery Update, Knowable, Data For India, Sandesh Opinion,
  Divya Bhaskar Original and more), plus 3 world feeds kept off until selected. Slow research feeds
  have per-source shelf lives so weekly/monthly reports do not vanish after 48 hours. Per-feed
  health and HTTP status, priority outlets, muted keywords, watchlist alerts, up to 3 custom HTTPS
  feeds, OPML export, and reading statistics with a chart.
- **Background**: offline feed cache, conditional GET (ETag/Last-Modified), hourly persisted
  JobScheduler refresh, watchlist notifications, light/dark/system/pure-black app themes.

## Architecture

MVVM with coroutines and `StateFlow`, no heavy frameworks:

```
app/src/main/java/com/pulsenews/reader/
  AppGraph.kt / PulseApp.kt        dependency graph, app startup, night mode
  data/
    Models.kt                      Story, sources, article/highlight models, JSON
    NewsSources (in Models.kt)     222 source definitions, core/opt-in sets + shelf life
    FeedParser.kt                  RSS 2.0 / RDF / Atom, HN Algolia, Lobsters, rss2json
    Clustering.kt                  hot score, 48h window, dedupe + clustering
    Network.kt                     OkHttp, conditional GET, JSON POST
    Repository.kt                  refresh queue, stable snapshot, pending-updates bar
    PulseStore.kt / Db.kt          storage boundary + SQLite feeds/read IDs/articles/highlights
    DbSchema.kt                    canonical schema + v1→v2→v3 migration SQL
    SettingsStore.kt               persisted settings, sources, saved, stats, read history
    PrefsPersistence.kt            single ordered background writer for prefs/SQLite
    ReadStatsCalc.kt               pure 7-day reading-statistics calculation
    ArticleExtractor.kt            local readability extraction + Jina fallback
  ui/                              Main/Reader/Sources/Settings, ViewModel, adapters
    FeedChipController.kt          category/filter chips
    FeedPullUpController.kt        pull-up mark-remaining gesture
    SourceRowController.kt         source row toggle/health/priority binding
    StoryActionMenu.kt             story long-press menu
    BaseActivity.kt / util/Insets  edge-to-edge system-bar + IME insets
  util/Diagnostics.kt              privacy-safe, redacted diagnostic logging
  job/RefreshJobService.kt         hourly background refresh
  notifications/                   watchlist channel + notifications
```

The release target is `compileSdk`/`targetSdk` 36 (Android 16) with edge-to-edge insets handled
on Main, Reader, Sources and Settings. Dependencies are declared in `gradle/libs.versions.toml`
and locked in `app/gradle.lockfile` / `settings-gradle.lockfile`.

## Build

Requirements: JDK 17 and Android SDK 36 (AGP 8.10.1, Kotlin 2.0.21, Gradle 8.11.1 via the
included wrapper).

```sh
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
./gradlew :app:bundleRelease
```

Outputs: `app/build/outputs/apk/debug/app-debug.apk`,
`app/build/outputs/apk/release/app-release.apk`, and
`app/build/outputs/bundle/release/app-release.aab` for Play. Release signing is optional locally:
copy `signing.properties.example` to `signing.properties` (git-ignored) and point it at your own
keystore to sign release builds. Never commit a keystore or passwords.

### Automated CI and releases

`.github/workflows/android-release.yml` runs on pull requests, pushes to `main`, and manual
dispatch:

1. A verification matrix on JDK 17 across Android API/SDK 35 (Android 15) and 36 (Android 16)
   runs `lintDebug`, unit tests, `assembleDebug`, and `assembleDebugAndroidTest`, while an API 35/36
   emulator matrix executes `connectedDebugAndroidTest`.
2. On non-PR runs from a human actor, the release job lints/tests again and builds the debug APK,
   signed minified release APK, and signed Play AAB.
3. The workflow verifies the APK with `apksigner`, verifies the AAB archive/JAR signature and
   required base entries, then preserves the automatic version rule: if the current `versionName`
   already has a tag it bumps the patch version and `versionCode` in `app/build.gradle`, commits
   that bump, pushes the `vX.Y.Z` tag, and creates/updates the GitHub Release with
   `PulseNews-vX.Y.Z-release.apk` and `PulseNews-vX.Y.Z-release.aab`.

Configure these repository secrets once (Settings → Secrets and variables → Actions):

- `ANDROID_KEYSTORE_BASE64` — base64 of `keystore/pulse-release.jks`
- `ANDROID_STORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

Local builds remain available as a backup and for quick checks.

### Play Store materials

- Privacy policy: `docs/privacy.html` (ready for GitHub Pages at
  `https://avilbopalia.github.io/pulse-news-android/privacy.html`)
- Data safety draft: `docs/data-safety.md`
- Listing copy/category/contact: `store/listing.md`
- Icon: `store/icon-512.png`; feature graphic: `store/feature-graphic-1024x500.png`
- Preview coverage and optional device screenshot helper: `docs/screenshots-and-previews.md`
- Owner-only Play Console steps: `docs/play-console-owner-actions.md`

## Scaling to hundreds of sources

- Feeds are stored per source in SQLite (no monolithic JSON blob); raw XML is not retained.
- Read history is stored in SQLite (latest 20,000 IDs, migrated from the old 500-ID prefs list).
  All outlet aliases in a cluster share read state, even when its representative changes.
- Refresh is oldest-first with a 15-minute per-source automatic age, six concurrent requests and
  a 90-second automatic time budget. Remaining stale sources drain on later runs instead of
  producing a multi-minute network burst. Manual refresh still forces every enabled source.
- Clustering runs on the repository dispatcher; filtering and search run on a single conflated
  background worker in `MainViewModel`, never on the UI thread. The feed UI is
  virtualized and paginated in 200-story windows that grow as you scroll to the end (25 items per
  source are parsed), so the whole filtered pool is reachable with no hard display cap. A unit test
  clusters 1,200 stories (200 sources
  × 6) in about 13 ms on this device.
- The Sources settings screen builds its rows eagerly; it is fine for a few hundred outlets, but
  should move to a RecyclerView if the catalog ever grows into the many hundreds.

## Verify / test

```sh
./gradlew :app:testDebugUnitTest          # JVM + Robolectric tests
./gradlew :app:lintDebug                  # Android lint
./gradlew :app:assembleDebugAndroidTest   # compile instrumentation tests
./gradlew :app:connectedDebugAndroidTest  # UI tests on a connected device/emulator
```

Unit coverage is consolidated into focused suites for the catalog/read state, feed parsing and
article extraction/clustering, read statistics, settings persistence/malformed prefs, SQLite
v1→v2→v3 migrations, refresh concurrency/watchlist notifications, UI feed/paging/swipe/gesture
logic, reader queue payloads, diagnostics/URL safety, and theme/configuration previews
(compact/default/tablet/RTL/dark/OLED/high text-scale). Instrumentation coverage exercises the
main feed/search/mark-read flow, reader OLED/save flow, sources count/mutes, settings panels and
theme application.

The parser and extractor were also smoke-tested against live BBC, Al Jazeera, Hacker News and
Lobsters feeds, plus a real BBC article (45 content blocks extracted). For the expanded catalog,
95 working directory/health responses and 32 specialist responses were fetched live and parsed
with the app's actual `FeedParser`; broken, blocked, empty and malformed candidates were excluded.

## Install

Download the APK from the GitHub Releases page (or build it from source), open it in the
phone's file manager and tap it; allow "install unknown apps" for that file manager when
Android asks. Watchlist alerts need the notification permission on Android 13+.
