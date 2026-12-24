package com.pulsenews.reader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NewsSourcesTest {
    @Test
    fun catalogHasUniqueReachableDefinitions() {
        assertEquals(NewsSources.ALL.size, NewsSources.ALL.map { it.id }.distinct().size)
        assertEquals(NewsSources.ALL.size, NewsSources.ALL.map { it.url }.distinct().size)
        assertEquals(NewsSources.ALL.size, NewsSources.BY_ID.size)
        assertTrue(NewsSources.ALL.all { it.url.startsWith("https://") })
        assertTrue(NewsSources.ALL.all { it.name.isNotBlank() && it.host.isNotBlank() })
        assertEquals(
            NewsSources.CATEGORY_ORDER.toSet(),
            NewsSources.ALL.map { it.category }.toSet(),
        )
    }

    @Test
    fun specialistFeedsAreEnabledAndDirectoryFeedsAreOptIn() {
        assertTrue(NewsSources.ADDED_IN_V3.all { it in NewsSources.BY_ID })
        assertTrue(NewsSources.OPTIONAL_IN_V3.all { it in NewsSources.BY_ID })
        assertTrue(NewsSources.ADDED_IN_V3.intersect(NewsSources.OPTIONAL_IN_V3).isEmpty())
        assertTrue(NewsSources.DEFAULT_ENABLED.containsAll(NewsSources.ADDED_IN_V3))
        assertTrue(NewsSources.ADDED_IN_V4.all { it in NewsSources.BY_ID })
        assertTrue(NewsSources.DEFAULT_ENABLED.containsAll(NewsSources.ADDED_IN_V4))
        assertTrue(NewsSources.ADDED_IN_V4.intersect(NewsSources.OPTIONAL_IN_V3).isEmpty())
        assertTrue(NewsSources.ADDED_IN_V5.all { it in NewsSources.BY_ID })
        assertTrue(NewsSources.DEFAULT_ENABLED.containsAll(NewsSources.ADDED_IN_V5))
        assertTrue(NewsSources.OPTIONAL_IN_V5.all { it in NewsSources.BY_ID })
        assertTrue(NewsSources.DEFAULT_ENABLED.intersect(NewsSources.OPTIONAL_IN_V5).isEmpty())
        assertTrue(NewsSources.ADDED_IN_V5.intersect(NewsSources.OPTIONAL_IN_V5).isEmpty())
        assertTrue(NewsSources.OPTIONAL_IN_V5.intersect(NewsSources.OPTIONAL_IN_V3).isEmpty())
        assertTrue(NewsSources.DEFAULT_ENABLED.intersect(NewsSources.OPTIONAL_IN_V3).isEmpty())
    }

    @Test
    fun gamingAndSportsAreNotInCatalog() {
        assertTrue(NewsSources.ALL.none { it.category == "sport" || it.category == "gaming" })
        assertTrue("sport" !in NewsSources.CATEGORY_ORDER)
        assertTrue("gaming" !in NewsSources.CATEGORY_ORDER)
    }
}
