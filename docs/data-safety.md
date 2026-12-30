# Play Console Data safety draft

Use this draft when completing **Play Console → App content → Data safety**. Confirm every answer
against the AAB you upload; the owner remains responsible for the final Console submission.

## High-level answers

- **Does your app collect or share any of the required user data types?** No.
- **Is all of the user data collected by your app encrypted in transit?** Not applicable — no
  developer-collected data. Feed/article requests use HTTPS.
- **Do you provide a way for users to request that their data be deleted?** Not applicable — all
  user data stays on-device and can be removed by clearing app storage/uninstalling. Users can
  also clear read history and cached articles in the app.
- **Is your app designed for children?** No (general news audience; not directed at children).

## Data types

| Category | Collected | Shared | Notes |
|---|---:|---:|---|
| Location | No | No | App does not request location permission. |
| Personal info | No | No | No accounts, login, contacts, or email collection. |
| Financial info | No | No | No purchases or payment data. |
| Health & fitness | No | No | None. |
| Messages | No | No | None. |
| Photos & videos | No | No | None. |
| Audio files | No | No | None. |
| Files & docs | No | No | None. |
| Calendar | No | No | None. |
| Contacts | No | No | None. |
| App activity | No | No | Read/saved/highlight/statistics data remains local on-device. |
| Web browsing | No | No | Feed/article requests are direct HTTPS content fetches, not developer collection. |
| App info & performance | No | No | No analytics or crash SDKs. |
| Device or other IDs | No | No | No advertising or tracking identifiers. |

## Third-party network endpoints (for policy transparency)

The app contacts enabled publishers' RSS/Atom/JSON feeds, Hacker News Algolia, Lobsters,
rss2json.com only as a custom-feed parsing fallback, and r.jina.ai only as an article-extraction
fallback. These are ephemeral content requests; the developer receives and stores none of that
data. If Play's review asks about these endpoints, point to `docs/privacy.html`.

## Store listing privacy fields

- **Privacy policy URL:** `https://avilbopalia.github.io/pulse-news-android/privacy.html`
  (after enabling GitHub Pages with `/docs` as the source).
- **Data deletion URL:** not required when the app has no accounts or developer-side data; use
  the same privacy policy URL if the form requires one.
