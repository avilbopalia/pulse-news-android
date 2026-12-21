package com.pulsenews.reader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedParserTest {
    private val now = 1_800_000_000_000L

    @Test
    fun parsesRssItemsWithCdataMediaAndDates() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0" xmlns:media="http://search.yahoo.com/mrss/" xmlns:dc="http://purl.org/dc/elements/1.1/">
              <channel>
                <title>BBC</title>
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
        val source = NewsSources.BY_ID.getValue("bbc")
        val stories = FeedParser.parseRss(source, xml, now)
        assertEquals(2, stories.size)
        assertEquals("Markets rally & stocks rise", stories[0].title)
        assertEquals("https://example.com/story-1", stories[0].url)
        assertEquals("https://images.example.com/a.jpg", stories[0].thumb)
        assertEquals("A useful summary of the story.", stories[0].summary)
        assertTrue(stories[0].time > 0)
        assertEquals("bbc", stories[0].srcId)
    }

    @Test
    fun parsesFeedWithUtf8Bom() {
        val xml = "\uFEFF<?xml version=\"1.0\" encoding=\"UTF-8\"?>" +
            "<rss version=\"2.0\"><channel><item>" +
            "<title>BOM story</title><link>https://example.com/bom</link>" +
            "</item></channel></rss>"

        val stories = FeedParser.parseRss(NewsSources.BY_ID.getValue("bbc"), xml, now)

        assertEquals(1, stories.size)
        assertEquals("BOM story", stories.single().title)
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

}
