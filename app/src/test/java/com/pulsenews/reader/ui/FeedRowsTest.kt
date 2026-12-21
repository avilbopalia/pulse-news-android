package com.pulsenews.reader.ui

import com.pulsenews.reader.data.Story
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedRowsTest {
    private fun story(id: String) = Story(
        id = id,
        title = "Story $id",
        url = "https://example.com/$id",
        src = "Example",
        srcId = "example",
        cat = "world",
    )

    @Test
    fun appendsEndRowWithShowingText() {
        val state = UiState(
            news = listOf(story("a")),
            totalNews = 10,
            endText = "Showing 1 of 10 · keep scrolling for more",
        )
        val rows = FeedRows.build(state)
        val last = rows.last()
        assertTrue(last is FeedRow.EndRow)
        assertEquals(
            "Showing 1 of 10 · keep scrolling for more",
            (last as FeedRow.EndRow).text,
        )
    }

    @Test
    fun noEndRowWhenEndTextBlank() {
        val state = UiState(news = listOf(story("a")), totalNews = 1, endText = "")
        assertTrue(FeedRows.build(state).none { it is FeedRow.EndRow })
    }

    @Test
    fun endRowIsFullSpan() {
        assertTrue(FeedRows.isFullSpan(FeedRow.EndRow("done")))
        assertEquals(FeedRows.TYPE_END, FeedRows.typeOf(FeedRow.EndRow("done")))
    }
}
