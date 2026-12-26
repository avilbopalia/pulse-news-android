package com.pulsenews.reader.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SwipeRulesTest {
    @Test
    fun categorySwipeReadKeepsCardInPlace() {
        assertFalse(SwipeRules.removesOnReadSwipe("tech", unreadOnly = false))
        assertFalse(SwipeRules.removesOnReadSwipe("all", unreadOnly = false))
        assertFalse(SwipeRules.removesOnReadSwipe("saved", unreadOnly = false))
    }

    @Test
    fun unreadViewsRemoveAfterSwipeRead() {
        assertTrue(SwipeRules.removesOnReadSwipe("unread", unreadOnly = false))
        assertTrue(SwipeRules.removesOnReadSwipe("tech", unreadOnly = true))
        assertTrue(SwipeRules.removesOnReadSwipe("all", unreadOnly = true))
        assertFalse(SwipeRules.removesOnReadSwipe("saved", unreadOnly = true))
    }

    @Test
    fun saveSwipeOnlyRemovesFromSavedView() {
        assertTrue(SwipeRules.removesOnSaveSwipe("saved", currentlySaved = true))
        assertFalse(SwipeRules.removesOnSaveSwipe("saved", currentlySaved = false))
        assertFalse(SwipeRules.removesOnSaveSwipe("tech", currentlySaved = true))
    }
}
