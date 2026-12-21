package com.pulsenews.reader.ui

/**
 * Tracks the first visible row using story identity as well as adapter position.
 *
 * Unread rows disappear after each batch, so positions alone are not stable. Keeping the previous
 * (already bounded) row list lets the next scroll find its anchor in that list without timers,
 * geometry passes, or copying story data.
 */
internal class AutoReadTracker {
    private var previousRows: List<FeedRow> = emptyList()
    private var previousFirst = -1

    fun update(rows: List<FeedRow>, firstVisible: Int, forward: Boolean): Set<String> {
        val oldRows = previousRows
        val oldFirst = previousFirst
        previousRows = rows
        previousFirst = firstVisible.takeIf { it in rows.indices } ?: -1

        if (!forward || firstVisible !in rows.indices || oldFirst !in oldRows.indices) {
            return emptySet()
        }

        val anchor = rows[firstVisible].trackingKey()
        val oldPosition = if (oldRows === rows) {
            firstVisible
        } else {
            oldRows.indexOfFirst { it.trackingKey() == anchor }
        }
        if (oldPosition <= oldFirst) return emptySet()

        val result = LinkedHashSet<String>()
        for (position in oldFirst until oldPosition) {
            when (val row = oldRows[position]) {
                is FeedRow.StoryRow -> if (!row.read) result.add(row.story.id)
                is FeedRow.HeroRow -> if (!row.read) result.add(row.story.id)
                is FeedRow.CardRow -> if (!row.read) result.add(row.story.id)
                else -> Unit
            }
        }
        return result
    }
}

private fun FeedRow.trackingKey(): String = when (this) {
    is FeedRow.StoryRow -> "story:${story.id}"
    is FeedRow.HeroRow -> "hero:${story.id}"
    is FeedRow.CardRow -> "card:${story.id}"
    is FeedRow.SectionRow -> "section:$cat"
    is FeedRow.SortRow -> "sort"
    FeedRow.NewBar -> "new"
    is FeedRow.EmptyRow -> "empty"
    is FeedRow.EndRow -> "end"
}
