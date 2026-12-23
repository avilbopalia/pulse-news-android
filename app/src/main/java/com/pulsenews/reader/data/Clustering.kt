package com.pulsenews.reader.data

import kotlin.math.max
import kotlin.math.min

private const val WINDOW_48H = 172_800_000L
private const val WINDOW_24H = 86_400_000L

/** Deduplication, cross-outlet clustering and the "hot" score, ported from Pulse. */
object Clustering {

    fun heat(story: Story, maxFeedTime: Long, priority: Boolean): Double {
        val recency = if (maxFeedTime > 0) {
            max(0.0, 1.0 - (maxFeedTime - story.time).toDouble() / WINDOW_24H)
        } else 0.0
        return story.w + min(0.35, story.rank) + recency * 0.3 + (if (priority) 0.5 else 0.0)
    }

    fun cluster(stories: List<Story>, isPriority: (Story) -> Boolean): List<Story> {
        val valid = stories.filter { it.time > 0 && it.title.isNotBlank() && it.url.isNotBlank() }
        if (valid.isEmpty()) return emptyList()
        val maxFeedTime = valid.maxOf { it.time }
        val day = valid.filter { maxFeedTime - it.time <= WINDOW_48H }
        val ranked = day
            .map { story -> story to heat(story, maxFeedTime, isPriority(story)) }
            .sortedByDescending { it.second }
            .map { it.first }

        val groups = LinkedHashMap<String, MutableList<Story>>()
        ranked.forEach { story ->
            groups.getOrPut(story.key.ifBlank { story.id }) { mutableListOf() }.add(story)
        }

        val representatives = groups.values.map { group ->
            val rep = group.first()
            val thumb = rep.thumb.ifBlank { group.firstOrNull { it.thumb.isNotBlank() }?.thumb.orEmpty() }
            val summary = rep.summary.ifBlank { group.firstOrNull { it.summary.isNotBlank() }?.summary.orEmpty() }
            val members = group.distinctBy { it.id }.take(6)
            rep.copy(thumb = thumb, summary = summary, cluster = members)
        }

        val ids = HashSet<String>()
        val urls = HashSet<String>()
        return representatives.filter { ids.add(it.id) && urls.add(it.url) }
    }

    fun signature(stories: List<Story>): Int =
        stories.take(40).joinToString("|") { it.id }.hashCode()
}
