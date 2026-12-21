package com.pulsenews.reader.ui

import com.pulsenews.reader.data.NewsSources
import com.pulsenews.reader.data.Story
import com.pulsenews.reader.data.isRead

sealed class FeedRow {
    object NewBar : FeedRow()
    data class SortRow(val sort: String) : FeedRow()

    data class SectionRow(val cat: String, val label: String, val count: Int) : FeedRow()
    data class StoryRow(
        val story: Story,
        val index: Int,
        val compact: Boolean,
        val read: Boolean,
        val saved: Boolean,
        val fontSize: Int,
    ) : FeedRow()

    data class HeroRow(
        val story: Story,
        val read: Boolean,
        val saved: Boolean,
        val fontSize: Int,
        val magazine: Boolean = false,
    ) : FeedRow()

    data class CardRow(
        val story: Story,
        val read: Boolean,
        val saved: Boolean,
        val fontSize: Int,
    ) : FeedRow()

    data class EmptyRow(val text: String, val hint: String, val action: String?) : FeedRow()
    data class EndRow(val text: String) : FeedRow()
}

object FeedRows {
    const val TYPE_NEW_BAR = 0
    const val TYPE_SORT = 1
    const val TYPE_SECTION = 2
    const val TYPE_STORY = 3
    const val TYPE_HERO = 4
    const val TYPE_CARD = 5
    const val TYPE_EMPTY = 6
    const val TYPE_END = 7

    fun typeOf(row: FeedRow): Int = when (row) {
        is FeedRow.NewBar -> TYPE_NEW_BAR
        is FeedRow.SortRow -> TYPE_SORT
        is FeedRow.SectionRow -> TYPE_SECTION
        is FeedRow.StoryRow -> TYPE_STORY
        is FeedRow.HeroRow -> TYPE_HERO
        is FeedRow.CardRow -> TYPE_CARD
        is FeedRow.EmptyRow -> TYPE_EMPTY
        is FeedRow.EndRow -> TYPE_END
    }

    fun isFullSpan(row: FeedRow): Boolean = when (row) {
        is FeedRow.StoryRow, is FeedRow.CardRow -> false
        else -> true
    }

    fun build(state: UiState): List<FeedRow> {
        val rows = mutableListOf<FeedRow>()
        if (state.pendingNew) rows.add(FeedRow.NewBar)
        if (state.news.isNotEmpty() && state.query.isEmpty() && state.category != "saved") {
            rows.add(FeedRow.SortRow(state.sort))
        }
        if (state.news.isEmpty()) {
            if (state.emptyText.isNotEmpty()) {
                rows.add(FeedRow.EmptyRow(state.emptyText, state.emptyHint, state.emptyAction))
            }
            return rows
        }
        val hero = state.hero
        if (hero != null) {
            rows.add(
                FeedRow.HeroRow(
                    hero,
                    hero.isRead(state.readIds),
                    state.savedIds.contains(hero.id),
                    state.fontSize,
                )
            )
        }
        val rest = state.news.filter { hero == null || it.id != hero.id }

        fun addStory(story: Story, index: Int) {
            val read = story.isRead(state.readIds)
            val saved = state.savedIds.contains(story.id)
            when (state.layout) {
                1 -> rows.add(FeedRow.CardRow(story, read, saved, state.fontSize))
                2 -> rows.add(FeedRow.HeroRow(story, read, saved, state.fontSize, magazine = true))
                3 -> rows.add(FeedRow.StoryRow(story, index, compact = true, read, saved, state.fontSize))
                else -> rows.add(FeedRow.StoryRow(story, index, compact = false, read, saved, state.fontSize))
            }
        }

        if (state.grouped) {
            NewsSources.CATEGORY_ORDER.forEach { cat ->
                val items = rest.filter { it.cat == cat }
                if (items.isNotEmpty()) {
                    rows.add(FeedRow.SectionRow(cat, cat, items.size))
                    items.forEachIndexed { index, story -> addStory(story, index) }
                }
            }
        } else {
            rest.forEachIndexed { index, story -> addStory(story, index) }
        }
        if (state.endText.isNotBlank()) rows.add(FeedRow.EndRow(state.endText))
        return rows
    }
}
