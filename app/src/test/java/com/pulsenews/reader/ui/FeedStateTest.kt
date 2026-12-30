package com.pulsenews.reader.ui

import com.pulsenews.reader.data.Story
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Consolidated pure-logic tests for feed rows, auto-read, paging, swipe and pull gestures. */
class FeedStateTest {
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
                FeedRow.StoryRow(story(id), 0, false, id in read, false, 1)
            }

    @Test
    fun buildsRowsWithSortSectionsAndEndMarker() {
        val state = UiState(
            news = listOf(story("a")),
            totalNews = 10,
            endText = "Showing 1 of 10",
        )
        val built = FeedRows.build(state)
        assertTrue(built[0] is FeedRow.SortRow)
        assertEquals(FeedRows.TYPE_END, FeedRows.typeOf(built.last()))
        assertTrue(FeedRows.isFullSpan(built.last()))
        assertFalse(FeedRows.isFullSpan(built.last { it is FeedRow.StoryRow }))

        val noEnd = FeedRows.build(UiState(news = listOf(story("a")), totalNews = 1, endText = ""))
        assertTrue(noEnd.none { it is FeedRow.EndRow })
    }

    @Test
    fun autoReadTracksPassedRowsAcrossRemovalAndFastScroll() {
        val tracker = AutoReadTracker()
        val original = rows("a", "b", "c")
        assertTrue(tracker.update(original, firstVisible = 1, forward = false).isEmpty())
        assertEquals(setOf("a"), tracker.update(original, firstVisible = 2, forward = true))

        // "a" was removed on scroll idle: the same visible story moved from position 2 to 1.
        val remaining = rows("b", "c")
        assertTrue(tracker.update(remaining, firstVisible = 1, forward = true).isEmpty())
        assertEquals(setOf("b"), tracker.update(remaining, firstVisible = 2, forward = true))

        val allTypes = listOf(
            FeedRow.HeroRow(story("hero"), read = false, saved = false, fontSize = 1),
            FeedRow.StoryRow(story("list"), 0, false, read = false, saved = false, fontSize = 1),
            FeedRow.CardRow(story("card"), read = false, saved = true, fontSize = 1),
            FeedRow.EmptyRow("end", hint = "", action = null),
        )
        val fast = AutoReadTracker()
        fast.update(allTypes, firstVisible = 0, forward = false)
        assertEquals(setOf("hero", "list", "card"), fast.update(allTypes, firstVisible = 3, forward = true))
    }

    @Test
    fun autoReadIgnoresCategoryChangesBackwardScrollsAndReadRows() {
        val tracker = AutoReadTracker()
        val initial = rows("a", "b")
        tracker.update(initial, firstVisible = 1, forward = false)
        assertTrue(tracker.update(rows("x", "y"), firstVisible = 2, forward = true).isEmpty())
        assertTrue(tracker.update(initial, firstVisible = 1, forward = false).isEmpty())
        assertTrue(tracker.update(initial, firstVisible = 1, forward = true).isEmpty())

        val trackerRead = AutoReadTracker()
        val readRows = rows("a", "b", read = setOf("a"))
        trackerRead.update(readRows, firstVisible = 1, forward = false)
        assertTrue(trackerRead.update(readRows, firstVisible = 2, forward = true).isEmpty())
    }

    @Test
    fun categoryPagingFollowsChipOrderAndWrapsInBothDirections() {
        val categories = listOf("world", "tech")
        assertEquals(
            listOf("all", "unread", "priority", "world", "tech", "saved"),
            CategoryPaging.pages(categories, hasPriority = true),
        )
        assertEquals("unread", CategoryPaging.next("all", categories, false, 1))
        assertEquals("priority", CategoryPaging.next("unread", categories, true, 1))
        assertEquals("world", CategoryPaging.next("unread", categories, false, 1))
        assertEquals("all", CategoryPaging.next("saved", categories, false, 1))
        assertEquals("all", CategoryPaging.next("unread", categories, false, -1))
        assertEquals("saved", CategoryPaging.next("all", categories, false, -1))
        assertEquals("tech", CategoryPaging.next("saved", categories, false, -1))
        assertNull(CategoryPaging.next("all", categories, false, 0))
    }

    @Test
    fun swipeRulesRemoveOnlyWhenTheRowNoLongerBelongs() {
        assertFalse(SwipeRules.removesOnReadSwipe("tech", unreadOnly = false))
        assertFalse(SwipeRules.removesOnReadSwipe("all", unreadOnly = false))
        assertFalse(SwipeRules.removesOnReadSwipe("saved", unreadOnly = false))
        assertTrue(SwipeRules.removesOnReadSwipe("unread", unreadOnly = false))
        assertTrue(SwipeRules.removesOnReadSwipe("tech", unreadOnly = true))
        assertTrue(SwipeRules.removesOnReadSwipe("all", unreadOnly = true))
        assertFalse(SwipeRules.removesOnReadSwipe("saved", unreadOnly = true))

        assertTrue(SwipeRules.removesOnSaveSwipe("saved", currentlySaved = true))
        assertFalse(SwipeRules.removesOnSaveSwipe("saved", currentlySaved = false))
        assertFalse(SwipeRules.removesOnSaveSwipe("tech", currentlySaved = true))
    }

    @Test
    fun pullUpTrackerTriggersOnlyAtBottomAndResetsWhenLeavingOrReversing() {
        val tracker = PullUpMarkReadTracker(threshold = 100f)
        assertEquals(0.5f, tracker.move(50f, atBottom = true), 0.001f)
        assertFalse(tracker.ready)
        assertFalse(tracker.shouldTrigger(atBottom = true))

        assertEquals(1f, tracker.move(50f, atBottom = true), 0.001f)
        assertTrue(tracker.ready)
        assertTrue(tracker.shouldTrigger(atBottom = true))
        assertFalse(tracker.shouldTrigger(atBottom = false))

        assertEquals(0f, tracker.move(20f, atBottom = false), 0.001f)
        assertFalse(tracker.ready)
        tracker.move(90f, atBottom = true)
        tracker.move(-60f, atBottom = true)
        assertEquals(0.3f, tracker.progress, 0.001f)
        tracker.reset()
        assertEquals(0f, tracker.progress, 0.001f)
    }
}
