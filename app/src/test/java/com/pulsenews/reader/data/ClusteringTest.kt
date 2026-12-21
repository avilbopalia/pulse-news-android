package com.pulsenews.reader.data

import com.pulsenews.reader.util.titleKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClusteringTest {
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
    fun titleKeysIgnoreCaseAndPunctuation() {
        assertEquals("bbc markets rally again", titleKey("BBC: Markets rally, again!"))
        assertEquals("markets rally again", titleKey("Markets rally, again!"))
    }

    @Test
    fun clustersSameStoryAcrossOutletsAndKeepsBestMedia() {
        val now = 1_800_000_000_000L
        val a = story("a", "Markets rally as inflation cools", "bbc", now - 1000, thumb = "")
        val b = story("b", "Markets rally as inflation cools", "guardian", now - 2000, thumb = "https://img/x.jpg")
        val c = story("c", "Completely different headline here", "npr", now - 3000)
        val result = Clustering.cluster(listOf(a, b, c)) { false }
        assertEquals(2, result.size)
        val cluster = result.first { it.clusterCount > 0 }
        assertEquals(2, cluster.cluster.size)
        assertEquals("https://img/x.jpg", cluster.thumb)
    }

    @Test
    fun dropsStoriesOlderThan48HoursAndDeduplicatesUrls() {
        val now = 1_800_000_000_000L
        val fresh = story("fresh", "Fresh story headline", "bbc", now)
        val old = story("old", "Old story headline", "bbc", now - 200_000_000L)
        val duplicate = story("fresh", "Fresh story headline", "guardian", now - 1000)
        val result = Clustering.cluster(listOf(fresh, old, duplicate)) { false }
        assertEquals(1, result.size)
        assertTrue(result.none { it.id == "old" })
    }

    @Test
    fun priorityOutletBoostsHotScore() {
        val story = story("a", "A story", "mint", 1_800_000_000_000L)
        val normal = Clustering.heat(story, story.time, priority = false)
        val boosted = Clustering.heat(story, story.time, priority = true)
        assertEquals(0.5, boosted - normal, 0.0001)
    }

    @Test
    fun handlesTwoHundredSources() {
        val now = 1_800_000_000_000L
        val stories = (0 until 200).flatMap { source ->
            (0 until 6).map { index ->
                story(
                    "s${source}_$index",
                    "Unique headline number $source $index from outlet $source",
                    "src$source",
                    now - (source * 1000L + index),
                    index,
                )
            }
        }
        val start = System.nanoTime()
        val result = Clustering.cluster(stories) { it.srcId == "src10" }
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        println("SCALE sources=200 stories=${stories.size} clustered=${result.size} timeMs=$elapsedMs")
        assertEquals(1200, stories.size)
        assertTrue(result.isNotEmpty())
        assertTrue("clustering took ${elapsedMs}ms", elapsedMs < 5000)
    }
}
