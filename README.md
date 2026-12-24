# Pulse News (Android)

Native Kotlin/Android version of the Pulse news reader: 173 direct RSS/JSON outlets across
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
- **Sources**: 173 validated outlets with 103 enabled by default; 67 additional directory feeds
  are opt-in (plus 3 world feeds kept off until selected) to preserve a bounded default refresh load. Per-feed health and HTTP status, priority
  outlets, muted keywords (dim or hide), watchlist keywords with notifications, up to 3 custom
  HTTPS feeds (direct fetch + rss2json fallback), OPML export, reading statistics with a chart.
- **Background**: offline feed cache, conditional GET (ETag/Last-Modified), hourly persisted
  JobScheduler refresh, watchlist notifications, light/dark/system/pure-black app themes.

## Architecture

MVVM with coroutines and `StateFlow`, no heavy frameworks:

```
app/src/main/java/com/pulsenews/reader/
  AppGraph.kt / PulseApp.kt        dependency graph, app startup, night mode
  data/
    Models.kt                      Story, sources, article/highlight models, JSON
    NewsSources (in Models.kt)     173 outlet definitions, core/opt-in defaults + categories
    FeedParser.kt                  RSS 2.0 / RDF / Atom, HN Algolia, Lobsters, rss2json
    Clustering.kt                  hot score, 48h window, dedupe + clustering
    Network.kt                     OkHttp, conditional GET, JSON POST
    Repository.kt                  refresh queue, stable snapshot, pending-updates bar
    Db.kt                          SQLite: feeds, 20k read IDs, articles, highlights, eviction
    SettingsStore.kt               prefs: sources/saved/mutes/watches + async read history
    ArticleExtractor.kt            local readability extraction + Jina fallback
  ui/                              Main/Reader/Sources/Settings, ViewModel, adapters
  job/RefreshJobService.kt         hourly background refresh
  notifications/                   watchlist channel + notifications
```

## Build

Requirements: JDK 17 and Android SDK 34 (AGP 8.7.3, Kotlin 2.0.21, Gradle 8.9 via the
included wrapper).

```sh
./gradlew :app:assembleRelease
```

Output: `app/build/outputs/apk/release/app-release.apk`. Release signing is optional locally:
copy `signing.properties.example` to `signing.properties` (git-ignored) and point it at your own
keystore to sign release builds. Never commit a keystore or passwords.

### Automated releases

Pushing to `main` runs `.github/workflows/android-release.yml`:

1. Runs unit tests and builds a signed minified release APK.
2. If the current `versionName` has not been released yet, tags and releases it; otherwise bumps
   the patch version and `versionCode` in `app/build.gradle` and commits that bump.
3. Pushes the `vX.Y.Z` tag and creates a GitHub Release with
   `PulseNews-vX.Y.Z-release.apk`.

Configure these repository secrets once (Settings → Secrets and variables → Actions):

- `ANDROID_KEYSTORE_BASE64` — base64 of `keystore/pulse-release.jks`
- `ANDROID_STORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

Local builds remain available as a backup and for quick checks.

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
gradle :app:testDebugUnitTest   # parser, clustering, read-state and catalog tests
gradle :app:lintDebug           # Android lint
```

The parser and extractor were also smoke-tested against live BBC, Al Jazeera, Hacker News and
Lobsters feeds, plus a real BBC article (45 content blocks extracted). For the expanded catalog,
95 working directory/health responses and 32 specialist responses were fetched live and parsed
with the app's actual `FeedParser`; broken, blocked, empty and malformed candidates were excluded.

## Install

Download the APK from the GitHub Releases page (or build it from source), open it in the
phone's file manager and tap it; allow "install unknown apps" for that file manager when
Android asks. Watchlist alerts need the notification permission on Android 13+.
