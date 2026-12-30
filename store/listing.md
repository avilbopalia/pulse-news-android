# Pulse News — Play Store listing copy

## Basic details

- **App name:** Pulse News (30 characters max)
- **Package name:** `com.pulsenews.reader` (permanent)
- **Category:** News & Magazines
- **Free or paid:** Free
- **Contains ads:** No
- **In-app purchases:** No
- **App access:** No login required; all features are available without an account.
- **Website:** https://github.com/avilbopalia/pulse-news-android
- **Privacy policy:** https://avilbopalia.github.io/pulse-news-android/privacy.html
- **Contact email:** 2153399+avilbopalia@users.noreply.github.com
- **Content rating:** Complete the Play questionnaire as a general news app (not directed at
  children; no user-generated public content, no ads, no purchases).

## Short description (80 characters max)

```
News, data reports and deep research from 222 sources. Offline.
```

## Full description

```
Pulse News is a fast, private, offline-first news reader. Follow 222 direct RSS, Atom and JSON sources
across world news, India, Gujarat, tech, AI and computer science, economy, environment, auto and
EV, personal finance, health, business and science — with optional entertainment, design, and
lifestyle feeds. Sports and gaming feeds are intentionally excluded.

DEEP REPORTS, DATA AND ESSAYS
- Opt in to 49 long-form research and data publications, including Our World in Data, ProPublica,
  ICIJ, Bellingcat, The Pudding, Epoch AI, Musings on Markets, Fraunhofer Battery Update, Knowable,
  Aeon, Works in Progress, KFF Research, Data For India, Sandesh Opinion and Divya Bhaskar Original.
- Analysis sources use longer story shelf lives so weekly and monthly reports do not disappear from
  the feed after 48 hours.

ONE CLEAN FEED
- Stories from different outlets are clustered together so you can see coverage at a glance.
- Hot and newest ordering, a 48-hour window, category sections, unread/priority/saved filters,
  outlet filters, and full-text search.
- Four layouts: list, cards, magazine, and compact.
- Optional auto-read as you scroll, pull-to-refresh, and pull up at the end to mark the rest read.

READ YOUR WAY
- Clean article extraction with a local offline cache, plus a readable fallback for hard-to-parse
  pages.
- Reader text sizes, sans/serif/mono fonts, and auto, paper, or pure-black OLED reading themes.
- Highlight paragraphs and attach notes; notes stay on your device.
- Next-story navigation and EinkBro support for e-ink devices.

SOURCES AND ALERTS
- Enable only the outlets you want and mark priority outlets to boost their stories.
- Per-source health and HTTP status, muted keywords, and watchlist keywords with on-device
  notifications.
- Add up to three custom HTTPS RSS feeds, export your sources as OPML, and view reading
  statistics.

PRIVATE BY DESIGN
- No account, no ads, no analytics, no tracking.
- Reading history, saved stories, highlights, and settings stay on your device.
- Light, dark, Flexoki, and pure-black OLED app themes.

Pulse News is open source:
https://github.com/avilbopalia/pulse-news-android
```

## Graphic assets in this repo

| Asset | Path | Spec |
|---|---|---|
| App icon | `store/icon-512.png` | 512 × 512 PNG, rendered from the adaptive vector |
| Feature graphic | `store/feature-graphic-1024x500.png` (editable source: `store/feature-graphic-source.svg`) | 1024 × 500 PNG |
| Privacy policy | `docs/privacy.html` | GitHub Pages page |
| Data safety draft | `docs/data-safety.md` | Console answers and endpoint notes |
| Preview coverage | `app/src/test/.../ConfigurationPreviewTest.kt` | compact/default/tablet/RTL/dark/OLED/high text scale |

## Phone screenshots (owner action on a real device)

Play requires 4–6 portrait phone screenshots. Capture them on a device after installing the
release/debug build:

1. **Main feed** — populated list with one clustered story and clearly readable category chips.
2. **Reader** — an article with lead image, clear typography, and a highlighted paragraph.
3. **Sources** — filter/mute chips and source health toggles.
4. **Settings** — theme selector dialog showing light/Flexoki/dark/OLED choices.
5. **Saved/Unread** — saved tab with the badge visible.
6. **Dark theme** — optional dark/OLED feed shot if the listing supports six.

Use a clean device/emulator with no personal notifications visible. Minimum 1080 px short side;
Play accepts 16:9 or 9:16 JPEG/PNG screenshots. Do not include device frames or misleading UI.
