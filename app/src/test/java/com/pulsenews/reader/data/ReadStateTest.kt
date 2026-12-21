package com.pulsenews.reader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadStateTest {
    private fun story(id: String) = Story(
        id = id,
        title = "Shared story $id",
        url = "https://example.com/$id",
        src = id,
        srcId = id,
        cat = "world",
    )

    @Test
    fun readStateSurvivesClusterRepresentativeChange() {
        val first = story("outlet-a")
        val second = story("outlet-b")
        val members = listOf(first, second)
        val oldRepresentative = first.copy(cluster = members)
        val newRepresentative = second.copy(cluster = members)
        val readIds = setOf("outlet-a")

        assertTrue(oldRepresentative.isRead(readIds))
        assertTrue(newRepresentative.isRead(readIds))
        assertFalse(newRepresentative.isRead(emptySet()))
    }

    @Test
    fun readToggleTargetsEveryOutletAliasOnce() {
        val first = story("outlet-a")
        val second = story("outlet-b")
        val representative = second.copy(cluster = listOf(first, second, second))

        assertEquals(
            listOf("outlet-b", "outlet-a"),
            representative.readIdentityIds(),
        )
    }

    @Test
    fun unrelatedStoryDoesNotInheritReadState() {
        val first = story("outlet-a")
        val second = story("outlet-b")
        val unrelated = story("outlet-c")
        val representative = second.copy(cluster = listOf(first, second))

        assertFalse(unrelated.isRead(setOf("outlet-a", "outlet-b")))
    }
}
