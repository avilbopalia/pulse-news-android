package com.pulsenews.reader.ui

import com.pulsenews.reader.data.Story
import com.pulsenews.reader.data.StoryJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression guard for the story-open crash: the reading queue used to be serialized into
 * the launch Intent, and once paginated windows grew past ~200 stories the payload exceeded
 * the Binder limit (TransactionTooLargeException on every tap). The queue now lives in
 * memory; only the single clicked story travels in the Intent.
 */
class ReaderQueueTest {
    private fun story(
        id: String,
        summary: String = "",
        cluster: List<Story> = emptyList(),
    ) = Story(
        id = id,
        title = "Story $id",
        url = "https://example.com/$id",
        src = "Example",
        srcId = "example",
        cat = "world",
        summary = summary,
        cluster = cluster,
    )

    @Test
    fun resolveQueueUsesPendingQueueContainingTheStory() {
        val a = story("a")
        val b = story("b")
        assertEquals(listOf(a, b), ReaderActivity.resolveQueue(a, listOf(a, b)))
    }

    @Test
    fun resolveQueueFallsBackToSingleStoryWhenPendingMisses() {
        val a = story("a")
        assertEquals(listOf(a), ReaderActivity.resolveQueue(a, listOf(story("x"))))
        assertEquals(listOf(a), ReaderActivity.resolveQueue(a, emptyList()))
    }

    @Test
    fun resolveQueueMatchesClusterMembers() {
        val member = story("member")
        val representative = story("rep", cluster = listOf(member))
        assertEquals(
            listOf(representative),
            ReaderActivity.resolveQueue(member, listOf(representative)),
        )
    }

    @Test
    fun singleStoryPayloadStaysFarBelowBinderLimit() {
        val members = (0..5).map { story("m$it", summary = "y".repeat(600)) }
        val representative = story("r", summary = "z".repeat(600), cluster = members)
        val json = StoryJson.toJson(representative, includeCluster = true).toString()
        assertTrue("payload was ${json.length} chars", json.length < 32_768)
    }
}
