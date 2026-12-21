package com.pulsenews.reader.ui

import com.pulsenews.reader.data.Story
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoReadTrackerTest {
    private fun story(id: String) = Story(
        id = id,
        title = "Story $id",
        url = "https://example.com/$id",
        src = "Example",
        srcId = "example",
        cat = "world",
    )

    private fun rows(vararg ids: String, read: Set<String> = emptySet()): List<FeedRow> =
        listOf(FeedRow.SortRow("hot")) +
            ids.map { id ->
                FeedRow.StoryRow(
                    story = story(id),
                    index = 0,
                    compact = false,
                    read = id in read,
                    saved = false,
                    fontSize = 1,
                )
            }

    @Test
    fun marksOnlyStoriesThatPassedAboveTheTop() {
        val tracker = AutoReadTracker()
        val rows = rows("a", "b", "c")

        assertTrue(tracker.update(rows, firstVisible = 1, forward = false).isEmpty())
        assertEquals(setOf("a"), tracker.update(rows, firstVisible = 2, forward = true))
        assertEquals(setOf("b"), tracker.update(rows, firstVisible = 3, forward = true))
        assertTrue(tracker.update(rows, firstVisible = 2, forward = false).isEmpty())
        assertTrue(tracker.update(rows, firstVisible = 2, forward = true).isEmpty())
    }

    @Test
    fun unreadRemovalDoesNotSkipTheNextStory() {
        val tracker = AutoReadTracker()
        val original = rows("a", "b", "c")

        tracker.update(original, firstVisible = 1, forward = false)
        assertEquals(setOf("a"), tracker.update(original, firstVisible = 2, forward = true))

        // "a" was removed on scroll idle: the same visible story moved from position 2 to 1.
        val remaining = rows("b", "c")
        assertTrue(tracker.update(remaining, firstVisible = 1, forward = true).isEmpty())
        assertEquals(setOf("b"), tracker.update(remaining, firstVisible = 2, forward = true))
    }

    @Test
    fun categoryChangeDoesNotMarkUnrelatedStories() {
        val tracker = AutoReadTracker()
        tracker.update(rows("a", "b"), firstVisible = 1, forward = false)

        assertTrue(tracker.update(rows("x", "y"), firstVisible = 2, forward = true).isEmpty())
    }

    @Test
    fun supportsFastScrollsAndAllStoryRowTypes() {
        val tracker = AutoReadTracker()
        val rows = listOf(
            FeedRow.HeroRow(story("hero"), read = false, saved = false, fontSize = 1),
            FeedRow.StoryRow(story("list"), 0, false, read = false, saved = false, fontSize = 1),
            FeedRow.CardRow(story("card"), read = false, saved = true, fontSize = 1),
            FeedRow.EmptyRow("end", hint = "", action = null),
        )

        tracker.update(rows, firstVisible = 0, forward = false)
        assertEquals(
            setOf("hero", "list", "card"),
            tracker.update(rows, firstVisible = 3, forward = true),
        )
    }

    @Test
    fun alreadyReadStoriesAreNotQueuedAgain() {
        val tracker = AutoReadTracker()
        val rows = rows("a", "b", read = setOf("a"))

        tracker.update(rows, firstVisible = 1, forward = false)
        assertTrue(tracker.update(rows, firstVisible = 2, forward = true).isEmpty())
    }
}
