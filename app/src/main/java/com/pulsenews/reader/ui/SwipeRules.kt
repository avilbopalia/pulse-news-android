package com.pulsenews.reader.ui

/** Pure swipe outcome rules shared by the feed gesture handler and unit tests. */
internal object SwipeRules {
    /**
     * A right swipe stays in place (greyed out) except in unread-only views, where the story no
     * longer belongs after being marked read.
     */
    fun removesOnReadSwipe(category: String, unreadOnly: Boolean): Boolean =
        category == "unread" || (unreadOnly && category != "saved")

    /** A left swipe only removes the row when unsaving from the saved view. */
    fun removesOnSaveSwipe(category: String, currentlySaved: Boolean): Boolean =
        category == "saved" && currentlySaved
}
