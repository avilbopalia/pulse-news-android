package com.pulsenews.reader.data

import com.pulsenews.reader.util.titleKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Test

/** Consolidated coverage for feed parsing, article extraction and story clustering. */
class FeedPipelineTest {
    private val now = 1_800_000_000_000L
    private val extractor = ArticleExtractor(Network())

    private fun story(
        id: String,
        title: String,
        srcId: String,
        time: Long,
        index: Int = 0,
        thumb: String = "",
        summary: String = "",
    ) = Story(
        id = id,
        title = title,
        url = "https://example.com/$id",
        thumb = thumb,
        src = srcId,
        srcId = srcId,
        cat = "world",
        summary = summary,
        key = titleKey(title),
        w = 1.0 - index / 40.0,
        time = time,
    )

    @Test
    fun parsesRssWithCdataMediaDatesAndBom() {
        val xml = "\uFEFF" + """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0" xmlns:media="http://search.yahoo.com/mrss/" xmlns:dc="http://purl.org/dc/elements/1.1/">
              <channel>
                <item>
                  <title><![CDATA[Markets rally &amp; stocks rise]]></title>
                  <link>https://example.com/story-1</link>
                  <description><![CDATA[<p>A useful summary of the story.</p>]]></description>
                  <pubDate>Fri, 19 Dec 2025 10:00:00 GMT</pubDate>
                  <media:content url="https://images.example.com/a.jpg" medium="image" />
                </item>
                <item>
                  <title>Second story</title>
                  <link>https://example.com/story-2</link>
                  <description>Plain summary</description>
                  <dc:date>2025-12-19T09:00:00Z</dc:date>
                </item>
              </channel>
            </rss>
        """.trimIndent()
        val stories = FeedParser.parseRss(NewsSources.BY_ID.getValue("bbc"), xml, now)
        assertEquals(2, stories.size)
        assertEquals("Markets rally & stocks rise", stories[0].title)
        assertEquals("https://example.com/story-1", stories[0].url)
        assertEquals("https://images.example.com/a.jpg", stories[0].thumb)
        assertEquals("A useful summary of the story.", stories[0].summary)
        assertTrue(stories[0].time > 0)
        assertEquals("bbc", stories[0].srcId)
    }

    @Test
    fun parsesAtomEntries() {
        val xml = """
            <feed xmlns="http://www.w3.org/2005/Atom">
              <entry>
                <title>Atom story</title>
                <link rel="alternate" href="https://example.com/atom" />
                <summary>Atom summary text</summary>
                <updated>2025-12-19T10:00:00Z</updated>
              </entry>
            </feed>
        """.trimIndent()
        val stories = FeedParser.parseRss(NewsSources.BY_ID.getValue("ars"), xml, now)
        assertEquals(1, stories.size)
        assertEquals("Atom story", stories[0].title)
        assertEquals("https://example.com/atom", stories[0].url)
    }

    @Test
    fun parsesHackerNewsAndFiltersLowPoints() {
        val json = """
            {"hits":[
              {"objectID":"1","title":"Show HN: A thing","url":"https://example.com/hn","points":42,"created_at":"2025-12-19T10:00:00.000Z"},
              {"objectID":"2","title":"Low score","url":"https://example.com/low","points":1,"created_at":"2025-12-19T09:00:00.000Z"}
            ]}
        """.trimIndent()
        val stories = FeedParser.parseHackerNews(json, now)
        assertEquals(1, stories.size)
        assertEquals(42, stories[0].pts)
        assertEquals("1", stories[0].id)
        assertEquals("tech", stories[0].cat)
    }

    @Test
    fun extractsStoryLeadImageAndDropsAuthorCards() {
        val leadDesktop = "https://www.hindustantimes.com/ht-img/img/2026/12/26/960x540/manpreet_photo.jpg"
        val leadMobile = "https://www.hindustantimes.com/ht-img/img/2026/12/26/400x225/manpreet_photo.jpg"
        val authorAvatar = "https://www.hindustantimes.com/ht-img/img/2026/06/29/original/ht-news-desk_123.png"
        val authorBio = "Follow the latest breaking news, major developments and agenda-setting stories from India and around the world. ".repeat(12)
        val html = """
            <html><body><main class="container"><div class="detailPage mainStory">
              <h1 class="artTitle">Indian-origin man missing in Canada</h1>
              <div class="bylineAvatars"><img src="$authorAvatar" alt="HT News Desk" width="32" height="32"/></div>
              <div class="listElements"><div class="artContent">
                <div class="storyParagraphFigure">
                  <p class="content">The local Canadian police on Tuesday issued an appeal seeking the public's help in locating a missing 30-year-old man.</p>
                  <figure class="artImage leadImage"><picture class="leadImageClass">
                    <source media="(min-width:768px)" srcSet="$leadDesktop" alt="Manpreet Singh"/>
                    <img src="$leadMobile" alt="Manpreet Singh" width="360" height="202"/>
                  </picture><figcaption><span>Manpreet Singh was last seen in Halifax</span><button type="button">more</button></figcaption></figure>
                </div>
                <p class="content">Police added that his car, a black Honda Civic, was found in Shad Bay on December 22.</p>
              </div></div>
              <section class="aboutAuthorSlider singleAuthor"><article class="aboutAuthorSliderCard">
                <img src="$authorAvatar" alt="HT News Desk" width="48" height="48"/>
                <h3>HT News Desk</h3><p class="aboutAuthorSliderBio">$authorBio</p>
              </article></section>
            </div></main></body></html>
        """.trimIndent()

        val result = extractor.extractHtml(
            html,
            "https://www.hindustantimes.com/india-news/indianorigin-man-missing-101798277382702.html",
        )
        val images = result.blocks.filter { it.type == ArticleBlockType.IMAGE }
        val text = result.blocks.filter { it.type != ArticleBlockType.IMAGE }.joinToString("\n") { it.text }

        assertEquals(listOf(leadDesktop), images.map { it.imageUrl })
        assertEquals("Manpreet Singh was last seen in Halifax", images.single().caption)
        assertTrue(text.contains("missing 30-year-old man"))
        assertTrue(text.contains("black Honda Civic"))
        assertFalse(text.contains("HT News Desk"))
        assertFalse(text.contains("Follow the latest breaking news"))
    }

    @Test
    fun stripsAboutAuthorArticleCardOnGenericSites() {
        val bio = "Author biography sentence describing decades of journalism experience. ".repeat(15)
        val html = """
            <html><body><main>
              <p>This is the real article body paragraph explaining what happened in the city today with full detail.</p>
              <p>Second paragraph adds eyewitness testimony and official response from local authorities on Tuesday.</p>
              <article class="aboutAuthorSliderCard">
                <img src="https://example.com/author-headshot.jpg" alt="Desk Author"/>
                <p>$bio</p>
              </article>
            </main></body></html>
        """.trimIndent()

        val result = extractor.extractHtml(html, "https://example.com/news/story")
        val text = result.blocks.joinToString("\n") { it.text }

        assertTrue(text.contains("real article body paragraph"))
        assertFalse(text.contains("Author biography sentence"))
        assertTrue(result.blocks.none { it.type == ArticleBlockType.IMAGE })
    }

    @Test
    fun clustersSameStoryAcrossOutletsAndKeepsBestMedia() {
        assertEquals("bbc markets rally again", titleKey("BBC: Markets rally, again!"))
        val base = 1_800_000_000_000L
        val a = story("a", "Markets rally as inflation cools", "bbc", base - 1000)
        val b = story("b", "Markets rally as inflation cools", "guardian", base - 2000, thumb = "https://img/x.jpg")
        val c = story("c", "Completely different headline here", "npr", base - 3000)
        val result = Clustering.cluster(listOf(a, b, c)) { false }

        assertEquals(2, result.size)
        val cluster = result.first { it.clusterCount > 0 }
        assertEquals(2, cluster.cluster.size)
        assertEquals("https://img/x.jpg", cluster.thumb)
    }

    @Test
    fun dropsStaleAndDuplicateStoriesAndBoostsPriorityOutlets() {
        val base = 1_800_000_000_000L
        val fresh = story("fresh", "Fresh story headline", "bbc", base)
        val old = story("old", "Old story headline", "bbc", base - 200_000_000L)
        val duplicate = story("fresh", "Fresh story headline", "guardian", base - 1000)
        val result = Clustering.cluster(listOf(fresh, old, duplicate)) { false }
        assertEquals(1, result.size)
        assertTrue(result.none { it.id == "old" })

        val sample = story("a", "A story", "mint", base)
        val normal = Clustering.heat(sample, sample.time, priority = false)
        val boosted = Clustering.heat(sample, sample.time, priority = true)
        assertEquals(0.5, boosted - normal, 0.0001)
    }

    @Test
    fun clustersTwoHundredSourcesWithinBudget() {
        val base = 1_800_000_000_000L
        val stories = (0 until 200).flatMap { source ->
            (0 until 6).map { index ->
                story(
                    "s${source}_$index",
                    "Unique headline number $source $index from outlet $source",
                    "src$source",
                    base - (source * 1000L + index),
                    index,
                )
            }
        }
        val start = System.nanoTime()
        val result = Clustering.cluster(stories) { it.srcId == "src10" }
        val elapsedMs = (System.nanoTime() - start) / 1_000_000

        assertEquals(1200, stories.size)
        assertTrue(result.isNotEmpty())
        assertTrue("clustering took ${elapsedMs}ms", elapsedMs < 5000)
    }
}

class ArticleExtractionCancellationTest {
    @Test
    fun cancelledDirectFetchDoesNotStartFallbackRequests() = runBlocking {
        val requested = mutableListOf<String>()
        val network = object : Network() {
            override suspend fun get(
                url: String,
                headers: Map<String, String>,
                etag: String,
                lastModified: String,
            ): HttpResult {
                requested += url
                throw CancellationException("reader closed")
            }
        }
        val extractor = ArticleExtractor(network)
        try {
            extractor.extract("https://example.com/story")
            fail("expected cancellation")
        } catch (_: CancellationException) {
            // Expected.
        }
        org.junit.Assert.assertEquals(1, requested.size)
    }
}
