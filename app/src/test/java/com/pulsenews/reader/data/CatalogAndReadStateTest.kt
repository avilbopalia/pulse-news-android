package com.pulsenews.reader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Consolidated checks for the source catalog and cluster-aware read state. */
class CatalogAndReadStateTest {
    private fun story(id: String) = Story(
        id = id,
        title = "Shared story $id",
        url = "https://example.com/$id",
        src = id,
        srcId = id,
        cat = "world",
    )

    @Test
    fun catalogHasUniqueReachableDefinitionsAndKnownCategories() {
        assertEquals(NewsSources.ALL.size, NewsSources.ALL.map { it.id }.distinct().size)
        assertEquals(NewsSources.ALL.size, NewsSources.ALL.map { it.url }.distinct().size)
        assertEquals(NewsSources.ALL.size, NewsSources.BY_ID.size)
        assertTrue(NewsSources.ALL.all { it.url.startsWith("https://") })
        assertTrue(NewsSources.ALL.all { it.name.isNotBlank() && it.host.isNotBlank() })
        assertEquals(NewsSources.CATEGORY_ORDER.toSet(), NewsSources.ALL.map { it.category }.toSet())
    }

    @Test
    fun catalogUpgradeAndOptionalSetsStayDisjoint() {
        val added = NewsSources.ADDED_IN_V2 + NewsSources.ADDED_IN_V3 +
            NewsSources.ADDED_IN_V4 + NewsSources.ADDED_IN_V5
        assertTrue(added.all { it in NewsSources.BY_ID })
        assertTrue(NewsSources.OPTIONAL_IN_V3.all { it in NewsSources.BY_ID })
        assertTrue(NewsSources.OPTIONAL_IN_V5.all { it in NewsSources.BY_ID })
        assertTrue(NewsSources.OPTIONAL_IN_V6.all { it in NewsSources.BY_ID })
        assertEquals(49, NewsSources.OPTIONAL_IN_V6.size)
        assertTrue(NewsSources.DEFAULT_ENABLED.containsAll(added))
        assertTrue(NewsSources.DEFAULT_ENABLED.intersect(NewsSources.OPTIONAL_IN_V3).isEmpty())
        assertTrue(NewsSources.DEFAULT_ENABLED.intersect(NewsSources.OPTIONAL_IN_V5).isEmpty())
        assertTrue(NewsSources.OPTIONAL_IN_V3.intersect(NewsSources.OPTIONAL_IN_V5).isEmpty())
        assertTrue(NewsSources.ADDED_IN_V5.intersect(NewsSources.OPTIONAL_IN_V5).isEmpty())
        assertTrue(NewsSources.OPTIONAL_IN_V6.all { NewsSources.BY_ID.getValue(it).shelfLifeDays > 2 })
        assertTrue(NewsSources.OPTIONAL_IN_V6.all { NewsSources.BY_ID.getValue(it).maxItems <= 15 })
        assertTrue(NewsSources.DEFAULT_ENABLED.intersect(NewsSources.OPTIONAL_IN_V6).isEmpty())
        assertTrue(NewsSources.OPTIONAL_IN_V3.intersect(NewsSources.OPTIONAL_IN_V6).isEmpty())
        assertTrue(NewsSources.OPTIONAL_IN_V5.intersect(NewsSources.OPTIONAL_IN_V6).isEmpty())
        assertTrue(NewsSources.ADDED_IN_V3.intersect(NewsSources.OPTIONAL_IN_V3).isEmpty())
    }

    @Test
    fun catalogExcludesNonNewsCategories() {
        assertTrue(NewsSources.ALL.none { it.category == "sport" || it.category == "gaming" })
        assertTrue("sport" !in NewsSources.CATEGORY_ORDER)
        assertTrue("gaming" !in NewsSources.CATEGORY_ORDER)
    }

    @Test
    fun readStateSurvivesClusterRepresentativeChangeAndIsolatesUnrelatedStories() {
        val first = story("outlet-a")
        val second = story("outlet-b")
        val members = listOf(first, second)
        val oldRepresentative = first.copy(cluster = members)
        val newRepresentative = second.copy(cluster = members)
        val readIds = setOf("outlet-a")

        assertTrue(oldRepresentative.isRead(readIds))
        assertTrue(newRepresentative.isRead(readIds))
        assertFalse(newRepresentative.isRead(emptySet()))
        assertFalse(story("outlet-c").isRead(setOf("outlet-a", "outlet-b")))
    }

    @Test
    fun longFormSourcesKeepResearchStoriesWithinShelfLifeWithoutExpandingNewsWindow() {
        val now = 1_800_000_000_000L
        fun item(id: String, srcId: String, ageDays: Int) = Story(
            id = id,
            title = "Insight $id",
            url = "https://example.com/$id",
            src = srcId,
            srcId = srcId,
            cat = "world",
            time = now - (ageDays * 86_400_000L).toLong(),
        )
        val input = listOf(
            item("fresh-news", "bbc", 0),
            item("five-day-news", "bbc", 5),
            item("two-week-research", "owid", 15),
            item("forty-day-research", "owid", 40),
        )
        val result = Clustering.cluster(input, isPriority = { false }, now = now).map { it.id }.toSet()
        assertEquals(setOf("fresh-news", "two-week-research"), result)
    }

    @Test
    fun readToggleTargetsEveryOutletAliasOnce() {
        val first = story("outlet-a")
        val second = story("outlet-b")
        val representative = second.copy(cluster = listOf(first, second, second))

        assertEquals(listOf("outlet-b", "outlet-a"), representative.readIdentityIds())
    }
}
