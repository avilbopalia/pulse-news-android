package com.pulsenews.reader.data

import com.pulsenews.reader.util.cleanInlineText
import com.pulsenews.reader.util.hostOf
import com.pulsenews.reader.util.parseTime
import com.pulsenews.reader.util.titleKey
import com.pulsenews.reader.util.upgradeHttps
import org.jsoup.Jsoup
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import kotlin.math.max
import kotlin.math.min

private val BAD_IMAGE = Regex(
    "adsct|bat\\.bing|spacer|1x1|pixel|placeholder|logo|icon|avatar|doubleclick|facebook\\.com|feedburner|feedsportal",
    RegexOption.IGNORE_CASE,
)
private val TRACKING_IMAGE = Regex(
    "adsct|bat\\.bing|spacer|1x1|pixel|doubleclick|feedburner|feedsportal",
    RegexOption.IGNORE_CASE,
)
private val BAD_THUMB_HOST = Regex("ndtvimg\\.com|toiimg\\.com|images\\.ft\\.com", RegexOption.IGNORE_CASE)
private val XML_CONTROL_CHARS = Regex("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]")
private val UNESCAPED_AMP = Regex("&(?!(?:amp|lt|gt|quot|apos|#\\d+|#x[0-9a-fA-F]+);)")

fun sanitizeImageUrl(raw: String?, thumb: Boolean = false): String {
    var url = raw?.trim().orEmpty()
    if (url.isEmpty() || url.startsWith("data:")) return ""
    if (url.startsWith("//")) url = "https:$url"
    if (!url.startsWith("http")) return ""
    if (url.endsWith(".svg", ignoreCase = true)) return ""
    // Reader images also filter logos/icons; thumbnails only drop trackers and known bad hosts,
    // since many outlets (e.g. Hindustan Times) put real photos under a /logo/ path.
    if (if (thumb) TRACKING_IMAGE.containsMatchIn(url) else BAD_IMAGE.containsMatchIn(url)) return ""
    if (thumb && BAD_THUMB_HOST.containsMatchIn(url)) return ""
    return upgradeHttps(url)
}

object FeedParser {

    fun parse(source: NewsSource, body: String, now: Long): List<Story> = when (source.kind) {
        FeedKind.HACKER_NEWS -> parseHackerNews(body, now)
        FeedKind.LOBSTERS -> parseLobsters(body, now)
        FeedKind.RSS -> parseRss(source, body, now)
    }

    fun parseRss(source: NewsSource, xml: String, now: Long): List<Story> {
        val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }.newPullParser()
        val cleanedXml = xml
            .removePrefix("\uFEFF")
            .replace(XML_CONTROL_CHARS, "")
            .replace(UNESCAPED_AMP, "&amp;")
        parser.setInput(StringReader(cleanedXml))
        val stories = mutableListOf<Story>()
        var inItem = false
        var itemDepth = 0
        var tag = ""
        val title = StringBuilder()
        val link = StringBuilder()
        val guid = StringBuilder()
        val description = StringBuilder()
        val content = StringBuilder()
        val date = StringBuilder()
        val atomLinks = mutableListOf<Pair<String, String>>()
        var thumb = ""
        var event = parser.eventType
        var index = 0

        fun finishItem() {
            val rawTitle = cleanInlineText(Jsoup.parseBodyFragment(title.toString()).text())
            var url = link.toString().trim()
            if (url.isBlank()) {
                url = atomLinks.firstOrNull { it.first.isBlank() || it.first == "alternate" }?.second
                    ?: atomLinks.firstOrNull()?.second.orEmpty()
            }
            if (url.isBlank()) url = guid.toString().trim()
            val rawDesc = if (description.isNotBlank()) description.toString() else content.toString()
            val contentStr = content.toString()
            val doc = Jsoup.parseBodyFragment(rawDesc)
            val summary = cleanInlineText(doc.text()).take(600)
            var image = sanitizeImageUrl(thumb, thumb = true)
            if (image.isBlank()) {
                val img = doc.select("img").firstOrNull()
                image = sanitizeImageUrl(
                    img?.attr("src") ?: img?.attr("data-src"),
                    thumb = true,
                )
            }
            if (image.isBlank() && content.isNotBlank() && rawDesc != contentStr) {
                // Many feeds (The Verge, NASA, TechCrunch) put the photo in content:encoded,
                // while the shorter description holds only the summary.
                val contentDoc = Jsoup.parseBodyFragment(contentStr)
                val img = contentDoc.select("img").firstOrNull()
                image = sanitizeImageUrl(
                    img?.attr("src") ?: img?.attr("data-src"),
                    thumb = true,
                )
            }
            val time = clampTime(parseTime(date.toString()), now, index)
            if (rawTitle.isNotBlank() && url.isNotBlank()) {
                stories.add(
                    Story(
                        id = url,
                        title = rawTitle,
                        url = url,
                        thumb = image,
                        src = source.name,
                        srcId = source.id,
                        cat = source.category,
                        summary = summary,
                        key = titleKey(rawTitle),
                        pts = 0,
                        rank = 0.0,
                        w = max(0.0, 1.0 - index.toDouble() / source.weightDenominator),
                        time = time,
                    )
                )
                index++
            }
            title.setLength(0); link.setLength(0); guid.setLength(0)
            description.setLength(0); content.setLength(0); date.setLength(0)
            atomLinks.clear(); thumb = ""
        }

        while (event != XmlPullParser.END_DOCUMENT && stories.size < source.maxItems) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val name = parser.name.orEmpty()
                    val local = name.substringAfter(':')
                    if (!inItem && (local == "item" || local == "entry")) {
                        inItem = true
                        itemDepth = parser.depth
                    } else if (inItem) {
                        tag = local
                        when (local) {
                            "link" -> {
                                val href = parser.getAttributeValue(null, "href").orEmpty()
                                if (href.isNotBlank()) {
                                    atomLinks.add(parser.getAttributeValue(null, "rel").orEmpty() to href)
                                }
                            }
                            "content", "thumbnail" -> {
                                // media:content / media:thumbnail carry the image in their url attribute.
                                val url = parser.getAttributeValue(null, "url").orEmpty()
                                if (url.isNotBlank() && thumb.isBlank()) thumb = url
                            }
                            "enclosure" -> {
                                val url = parser.getAttributeValue(null, "url").orEmpty()
                                val type = parser.getAttributeValue(null, "type").orEmpty()
                                if (url.isNotBlank() && (type.startsWith("image") || type.isBlank()) && thumb.isBlank()) {
                                    thumb = url
                                }
                            }
                        }
                    }
                }
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> {
                    if (inItem) {
                        val text = parser.text.orEmpty()
                        when (tag) {
                            "title" -> title.append(text)
                            "link" -> link.append(text)
                            "guid", "id" -> if (guid.isEmpty()) guid.append(text)
                            "description", "summary" -> description.append(text)
                            "encoded", "content" -> content.append(text)
                            "pubDate", "date", "published", "updated" -> if (date.isEmpty()) date.append(text)
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val local = parser.name.orEmpty().substringAfter(':')
                    if (inItem && (local == "item" || local == "entry") && parser.depth == itemDepth) {
                        finishItem()
                        inItem = false
                    }
                    if (inItem) tag = ""
                }
            }
            event = parser.next()
        }
        return stories
    }

    private fun clampTime(parsed: Long, now: Long, index: Int): Long {
        val t = if (parsed > 0) parsed else now - index * 60_000L
        return min(t, now + 300_000L)
    }

    fun parseHackerNews(body: String, now: Long): List<Story> {
        val hits = JSONObject(body).optJSONArray("hits") ?: JSONArray()
        val out = mutableListOf<Story>()
        var k = 0
        for (i in 0 until hits.length()) {
            val h = hits.optJSONObject(i) ?: continue
            val title = cleanInlineText(Jsoup.parseBodyFragment(h.optString("title")).text())
            val points = h.optInt("points")
            if (title.isBlank() || points < 5) continue
            val objectId = h.optString("objectID")
            val url = h.optString("url").ifBlank { h.optString("story_url") }
                .ifBlank { "https://news.ycombinator.com/item?id=$objectId" }
            val summary = cleanInlineText(Jsoup.parseBodyFragment(h.optString("story_text")).text()).take(600)
            out.add(
                Story(
                    id = objectId.ifBlank { url },
                    title = title,
                    url = url,
                    thumb = "",
                    src = "Hacker News",
                    srcId = "hn",
                    cat = "tech",
                    summary = summary,
                    key = titleKey(title),
                    pts = points,
                    rank = min(1.0, points / 200.0),
                    w = max(0.0, 1.0 - k / 60.0),
                    time = clampTime(parseTime(h.optString("created_at")), now, k),
                )
            )
            k++
        }
        return out
    }

    fun parseLobsters(body: String, now: Long): List<Story> {
        val items = JSONArray(body)
        val out = mutableListOf<Story>()
        for (i in 0 until items.length()) {
            val s = items.optJSONObject(i) ?: continue
            val title = cleanInlineText(Jsoup.parseBodyFragment(s.optString("title")).text())
            if (title.isBlank()) continue
            val shortUrl = s.optString("short_id_url")
            val url = s.optString("url").ifBlank { s.optString("comments_url") }.ifBlank { shortUrl }
            if (url.isBlank()) continue
            val summary = cleanInlineText(Jsoup.parseBodyFragment(s.optString("description")).text()).take(600)
            out.add(
                Story(
                    id = shortUrl.ifBlank { url },
                    title = title,
                    url = url,
                    thumb = "",
                    src = "Lobsters",
                    srcId = "lobsters",
                    cat = "tech",
                    summary = summary,
                    key = titleKey(title),
                    pts = s.optInt("score"),
                    rank = min(1.0, s.optInt("score") / 200.0),
                    w = max(0.0, 1.0 - i / 25.0),
                    time = clampTime(parseTime(s.optString("created_at")), now, i),
                )
            )
        }
        return out
    }

    fun customSource(index: Int, url: String): NewsSource = NewsSource(
        id = "custom$index",
        name = hostOf(url),
        host = hostOf(url),
        category = "world",
        url = url,
        weightDenominator = 20,
        maxItems = 15,
    )

    /** rss2json fallback for custom feeds whose host blocks direct fetching. */
    fun parseRss2Json(source: NewsSource, body: String, now: Long): List<Story> {
        val root = JSONObject(body)
        if (root.optString("status") != "ok") return emptyList()
        val items = root.optJSONArray("items") ?: return emptyList()
        val out = mutableListOf<Story>()
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val title = cleanInlineText(Jsoup.parseBodyFragment(item.optString("title")).text())
            val url = item.optString("link")
            if (title.isBlank() || url.isBlank()) continue
            val doc = Jsoup.parseBodyFragment(item.optString("description"))
            val enclosure = item.optJSONObject("enclosure")
            val encUrl = if (enclosure?.optString("type")?.startsWith("image") == true) {
                enclosure.optString("link")
            } else ""
            val image = sanitizeImageUrl(
                item.optString("thumbnail").ifBlank { encUrl }
                    .ifBlank { doc.select("img").firstOrNull()?.attr("src").orEmpty() },
                thumb = true,
            )
            out.add(
                Story(
                    id = url,
                    title = title,
                    url = url,
                    thumb = image,
                    src = source.name,
                    srcId = source.id,
                    cat = source.category,
                    summary = cleanInlineText(doc.text()).take(600),
                    key = titleKey(title),
                    pts = 0,
                    rank = 0.0,
                    w = max(0.0, 1.0 - i / 20.0),
                    time = clampTime(parseTime(item.optString("pubDate")), now, i),
                )
            )
        }
        return out
    }
}
