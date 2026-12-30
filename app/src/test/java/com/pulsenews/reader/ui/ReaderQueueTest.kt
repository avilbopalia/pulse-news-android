package com.pulsenews.reader.ui

import com.pulsenews.reader.data.Story
import com.pulsenews.reader.data.StoryJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The queue lives in memory; only one story travels in the launch Intent. This prevents the
 * Binder TransactionTooLargeException that used to happen on large paginated queues.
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
    fun resolvesPendingQueueByStoryOrClusterMemberAndFallsBackToSingleStory() {
        val a = story("a")
        val b = story("b")
        val member = story("member")
        val representative = story("rep", cluster = listOf(member))

        assertEquals(listOf(a, b), ReaderActivity.resolveQueue(a, listOf(a, b)))
        assertEquals(listOf(representative), ReaderActivity.resolveQueue(member, listOf(representative)))
        assertEquals(listOf(a), ReaderActivity.resolveQueue(a, listOf(story("x"))))
        assertEquals(listOf(a), ReaderActivity.resolveQueue(a, emptyList()))
    }

    @Test
    fun singleStoryPayloadStaysFarBelowBinderLimit() {
        val members = (0..5).map { story("m$it", summary = "y".repeat(600)) }
        val representative = story("r", summary = "z".repeat(600), cluster = members)
        val json = StoryJson.toJson(representative, includeCluster = true).toString()
        assertTrue("payload was ${json.length} chars", json.length < 32_768)
    }
}
