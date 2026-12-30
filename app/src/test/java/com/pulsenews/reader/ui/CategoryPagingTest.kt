package com.pulsenews.reader.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CategoryPagingTest {
    private val categories = listOf("world", "tech")

    @Test
    fun pagesFollowChipOrderAndEndWithSaved() {
        assertEquals(
            listOf("all", "unread", "priority", "world", "tech", "saved"),
            CategoryPaging.pages(categories, hasPriority = true),
        )
        assertEquals(
            listOf("all", "unread", "world", "tech", "saved"),
            CategoryPaging.pages(categories, hasPriority = false),
        )
    }

    @Test
    fun leftSwipeMovesForwardAndWraps() {
        assertEquals("unread", CategoryPaging.next("all", categories, false, 1))
        assertEquals("world", CategoryPaging.next("unread", categories, false, 1))
        assertEquals("all", CategoryPaging.next("saved", categories, false, 1))
    }

    @Test
    fun rightSwipeMovesBackwardAndWraps() {
        assertEquals("all", CategoryPaging.next("unread", categories, false, -1))
        assertEquals("saved", CategoryPaging.next("all", categories, false, -1))
        assertEquals("tech", CategoryPaging.next("saved", categories, false, -1))
    }

    @Test
    fun priorityIsIncludedOnlyWhenAvailable() {
        assertEquals("priority", CategoryPaging.next("unread", categories, true, 1))
        assertEquals("world", CategoryPaging.next("unread", categories, false, 1))
    }

    @Test
    fun zeroDirectionDoesNothing() {
        assertNull(CategoryPaging.next("all", categories, false, 0))
    }
}
