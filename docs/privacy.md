# Pulse News — Privacy Policy

Last updated: December 30, 2026

**Summary:** Pulse News has no account, no ads, no analytics, and no developer-operated server.
Your reading history, saved stories, highlights, settings, and cached article text stay on your
device.

## Data stored on your device

Pulse News keeps sources/priorities/muted and watchlist keywords, layout/theme/text preferences,
cached feed and article text, highlights/notes, read and saved stories, reading statistics,
watchlist alert history, and custom feed URLs in its private app storage. Android backup is
disabled, so this data is not included in cloud backups. You can clear cached articles or read
history in Settings, or remove all app data by clearing storage or uninstalling.

## Network requests

To show news, the app connects directly over HTTPS to the publishers and feed endpoints you
enable (RSS, Atom, Hacker News Algolia, Lobsters). Those servers receive standard request
information such as your IP address and user agent and apply their own privacy policies.

- Custom RSS feeds are fetched directly and may fall back to rss2json.com for parsing.
- If an article cannot be extracted locally, the app may request the article URL through
  r.jina.ai to extract readable text.
- Pulse News does not send your local read history, saved stories, keywords, or notes to these
  services.

## Notifications

Optional watchlist notifications are generated on-device. There is no remote push service.
Background refresh uses Android's local JobScheduler, and the only non-network permission beyond
notifications is `RECEIVE_BOOT_COMPLETED` to restore that local schedule.

## No tracking or sale of data

Pulse News contains no ads, analytics, crash-reporting SDKs, or tracking identifiers. The
developer does not collect, sell, rent, or share personal information.

## Contact

Open-source repository: <https://github.com/avilbopalia/pulse-news-android>

Email: <2153399+avilbopalia@users.noreply.github.com>
