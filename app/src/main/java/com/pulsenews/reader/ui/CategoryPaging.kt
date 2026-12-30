package com.pulsenews.reader.ui

/** Bottom/top-bar category pages in chip order, with Saved at the end. */
internal object CategoryPaging {
    fun pages(categories: List<String>, hasPriority: Boolean): List<String> = buildList {
        add("all")
        add("unread")
        if (hasPriority) add("priority")
        addAll(categories)
        add("saved")
    }

    /** Direction +1 = next page (left swipe), -1 = previous page (right swipe). */
    fun next(
        current: String,
        categories: List<String>,
        hasPriority: Boolean,
        direction: Int,
    ): String? {
        val pages = pages(categories, hasPriority)
        if (pages.isEmpty() || direction == 0) return null
        val index = pages.indexOf(current).let { if (it >= 0) it else 0 }
        val step = if (direction > 0) 1 else -1
        val target = pages[(index + step + pages.size) % pages.size]
        return target.takeIf { it != current }
    }
}
