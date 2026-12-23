package com.pulsenews.reader.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.google.android.material.R as MaterialR
import com.pulsenews.reader.R
import com.pulsenews.reader.data.Story
import com.pulsenews.reader.databinding.ItemCardBinding
import com.pulsenews.reader.databinding.ItemEmptyBinding
import com.pulsenews.reader.databinding.ItemEndBinding
import com.pulsenews.reader.databinding.ItemHeroBinding
import com.pulsenews.reader.databinding.ItemNewStoriesBinding
import com.pulsenews.reader.databinding.ItemSectionBinding
import com.pulsenews.reader.databinding.ItemSortBinding
import com.pulsenews.reader.databinding.ItemStoryBinding
import com.pulsenews.reader.util.circleDrawable
import com.pulsenews.reader.util.colorAttr
import com.pulsenews.reader.util.dp
import com.pulsenews.reader.util.placeholderDrawable
import com.pulsenews.reader.util.roundedDrawable
import com.pulsenews.reader.util.timeAgo
import com.pulsenews.reader.util.tint
import com.pulsenews.reader.util.upgradeHttps

interface FeedListener {
    fun onOpen(story: Story)
    fun onLongPress(story: Story, anchor: View)
    fun onToggleSave(story: Story)
    fun onShare(story: Story)
    fun onCoverage(story: Story)
    fun onSortClick()
    fun onApplyPending()
    fun onEmptyAction(action: String)
}

class FeedAdapter(private val listener: FeedListener) :
    ListAdapter<FeedRow, RecyclerView.ViewHolder>(DIFF) {

    fun rowAt(position: Int): FeedRow = getItem(position)

    override fun getItemViewType(position: Int): Int = FeedRows.typeOf(getItem(position))

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            FeedRows.TYPE_NEW_BAR -> NewBarVH(ItemNewStoriesBinding.inflate(inflater, parent, false))
            FeedRows.TYPE_SORT -> SortVH(ItemSortBinding.inflate(inflater, parent, false))
            FeedRows.TYPE_SECTION -> SectionVH(ItemSectionBinding.inflate(inflater, parent, false))
            FeedRows.TYPE_STORY -> StoryVH(ItemStoryBinding.inflate(inflater, parent, false))
            FeedRows.TYPE_HERO -> HeroVH(ItemHeroBinding.inflate(inflater, parent, false))
            FeedRows.TYPE_CARD -> CardVH(ItemCardBinding.inflate(inflater, parent, false))
            FeedRows.TYPE_END -> EndVH(ItemEndBinding.inflate(inflater, parent, false))
            else -> EmptyVH(ItemEmptyBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = getItem(position)) {
            is FeedRow.NewBar -> (holder as NewBarVH).bind()
            is FeedRow.SortRow -> (holder as SortVH).bind(row)
            is FeedRow.SectionRow -> (holder as SectionVH).bind(row)
            is FeedRow.StoryRow -> (holder as StoryVH).bind(row)
            is FeedRow.HeroRow -> (holder as HeroVH).bind(row)
            is FeedRow.CardRow -> (holder as CardVH).bind(row)
            is FeedRow.EmptyRow -> (holder as EmptyVH).bind(row)
            is FeedRow.EndRow -> (holder as EndVH).bind(row)
        }
    }

    private fun rowSize(fontSize: Int): Float = when (fontSize) {
        0 -> 14f
        2 -> 19f
        else -> 16f
    }

    /** Resolve theme/category colors once per adapter instead of on every bind. */
    private class ThemeColors(context: Context) {
        val onSurface = context.colorAttr(MaterialR.attr.colorOnSurface)
        val muted = context.colorAttr(MaterialR.attr.colorOnSurfaceVariant)
        val accent = context.colorAttr(MaterialR.attr.colorPrimary)
        private val categories = HashMap<String, Int>()

        fun category(context: Context, cat: String): Int =
            categories.getOrPut(cat) { categoryColor(context, cat) }
    }

    private var themeColors: ThemeColors? = null

    private fun colors(context: Context): ThemeColors =
        themeColors ?: ThemeColors(context).also { themeColors = it }

    private fun bindThumb(image: ImageView, url: String) {
        if (image.tag == url) return
        image.tag = url
        if (url.isNotBlank()) {
            image.visibility = View.VISIBLE
            Glide.with(image).load(upgradeHttps(url)).centerCrop().into(image)
        } else {
            image.visibility = View.GONE
            Glide.with(image).clear(image)
            image.setImageDrawable(null)
        }
    }

    private fun bindPlaceholder(view: View, tint: Int, radiusPx: Float) {
        val key = "$tint|$radiusPx"
        if (view.tag == key) return
        view.tag = key
        view.background = placeholderDrawable(tint, radiusPx)
    }

    inner class NewBarVH(private val binding: ItemNewStoriesBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind() {
            binding.root.setOnClickListener { listener.onApplyPending() }
        }
    }

    inner class SortVH(private val binding: ItemSortBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(row: FeedRow.SortRow) {
            val context = binding.root.context
            val hot = row.sort == "hot"
            val muted = colors(context).muted
            binding.sortIcon.setImageResource(if (hot) R.drawable.ic_fire else R.drawable.ic_clock)
            binding.sortIcon.tint(muted)
            binding.sortLabel.text =
                context.getString(if (hot) R.string.order_hot else R.string.order_new)
            binding.sortLabel.setTextColor(muted)
            binding.root.setOnClickListener { listener.onSortClick() }
        }
    }

    inner class SectionVH(private val binding: ItemSectionBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(row: FeedRow.SectionRow) {
            val context = binding.root.context
            val tint = colors(context).category(context, row.cat)
            binding.sectionDot.background = circleDrawable(tint)
            binding.sectionTitle.text = categoryLabel(context, row.cat).uppercase()
            binding.sectionTitle.setTextColor(tint)
            binding.sectionCount.text = row.count.toString()
        }
    }

    inner class StoryVH(val binding: ItemStoryBinding) : RecyclerView.ViewHolder(binding.root) {
        var bound: Story? = null
            private set

        init {
            binding.root.setOnClickListener { bound?.let { listener.onOpen(it) } }
            binding.root.setOnLongClickListener {
                bound?.let { listener.onLongPress(it, binding.root) }
                true
            }
            binding.metaCluster.setOnClickListener { bound?.let { listener.onCoverage(it) } }
        }

        fun bind(row: FeedRow.StoryRow) {
            val story = row.story
            bound = story
            val context = binding.root.context
            val theme = colors(context)
            val onSurface = theme.onSurface
            val mutedColor = theme.muted
            val tint = if (story.muted) mutedColor else theme.category(context, story.cat)
            val compact = row.compact

            binding.root.visibility = View.VISIBLE
            binding.root.alpha = if (story.muted) 0.5f else 1f
            val barKey = "$tint|${row.read || story.muted}|$compact"
            if (binding.colorBar.tag != barKey) {
                binding.colorBar.tag = barKey
                binding.colorBar.background = roundedDrawable(tint, context.dp(1.5f).toFloat())
                binding.colorBar.alpha = if (row.read || story.muted) 0.35f else 1f
                binding.colorBar.layoutParams = binding.colorBar.layoutParams.apply {
                    height = context.dp(if (compact) 26f else 34f)
                }
            }

            binding.storyTitle.text = story.title
            binding.storyTitle.textSize = if (story.muted) 13f else rowSize(row.fontSize)
            binding.storyTitle.maxLines = when {
                story.muted -> 1
                compact -> 2
                else -> 3
            }
            binding.storyTitle.setTypeface(
                Typeface.DEFAULT,
                if (row.read || story.muted) Typeface.NORMAL else Typeface.BOLD,
            )
            binding.storyTitle.setTextColor(if (row.read || story.muted) mutedColor else onSurface)

            val showSummary = !compact && !story.muted && story.summary.isNotBlank()
            binding.storySummary.visibility = if (showSummary) View.VISIBLE else View.GONE
            if (showSummary) binding.storySummary.text = story.summary

            binding.metaSrc.text = story.src
            binding.metaSrc.setTextColor(tint)
            binding.metaPoints.visibility = if (story.pts > 0 && !story.muted) View.VISIBLE else View.GONE
            if (story.pts > 0) binding.metaPoints.text = "▲ ${story.pts}"
            binding.metaCat.visibility = if (story.muted) View.GONE else View.VISIBLE
            binding.metaCat.text = "· ${categoryLabel(context, story.cat)}"
            binding.metaTime.text = timeAgo(context, story.time)
            binding.metaRss.visibility = if (story.muted) View.GONE else View.VISIBLE
            binding.metaRss.text = "· " + context.getString(R.string.rss)
            binding.metaCluster.visibility =
                if (story.clusterCount > 1 && !story.muted) View.VISIBLE else View.GONE
            if (story.clusterCount > 1) binding.metaCluster.text = "+${story.clusterCount - 1}"
            binding.metaSaved.visibility = if (row.saved && !story.muted) View.VISIBLE else View.GONE

            binding.thumbContainer.visibility = if (compact || story.muted) View.GONE else View.VISIBLE
            if (!compact && !story.muted) {
                binding.thumbPlaceholder.text = story.src.take(2).uppercase()
                binding.thumbPlaceholder.setTextColor(tint)
                bindPlaceholder(binding.thumbPlaceholder, tint, context.dp(8f).toFloat())
                bindThumb(binding.storyThumb, story.thumb)
            }
        }
    }

    inner class HeroVH(private val binding: ItemHeroBinding) : RecyclerView.ViewHolder(binding.root) {
        private var bound: Story? = null

        init {
            binding.heroCluster.setOnClickListener { bound?.let { listener.onCoverage(it) } }
            binding.heroSave.setOnClickListener { bound?.let { listener.onToggleSave(it) } }
            binding.heroShare.setOnClickListener { bound?.let { listener.onShare(it) } }
            binding.root.setOnClickListener { bound?.let { listener.onOpen(it) } }
            binding.root.setOnLongClickListener {
                bound?.let { listener.onLongPress(it, binding.root) }
                true
            }
        }

        fun bind(row: FeedRow.HeroRow) {
            val story = row.story
            bound = story
            val context = binding.root.context
            val theme = colors(context)
            val onSurface = theme.onSurface
            val muted = theme.muted
            val accent = theme.accent
            val tint = theme.category(context, story.cat)

            binding.heroPlaceholder.text = "${story.src.uppercase()}\n${categoryLabel(context, story.cat).uppercase()}"
            binding.heroPlaceholder.setTextColor(tint)
            bindPlaceholder(binding.heroPlaceholder, tint, context.dp(12f).toFloat())
            val heightKey = if (story.thumb.isBlank()) "96" else "200"
            if (binding.heroImageContainer.tag != heightKey) {
                binding.heroImageContainer.tag = heightKey
                binding.heroImageContainer.layoutParams = binding.heroImageContainer.layoutParams.apply {
                    height = context.dp(if (story.thumb.isBlank()) 96f else 200f)
                }
            }
            bindThumb(binding.heroImage, story.thumb)

            binding.heroCat.text = categoryLabel(context, story.cat)
            binding.heroCat.setTextColor(tint)
            binding.heroCluster.visibility = if (story.clusterCount > 1) View.VISIBLE else View.GONE
            if (story.clusterCount > 1) {
                binding.heroCluster.text = "+${story.clusterCount - 1} ${context.getString(R.string.coverage)}"
            }
            binding.heroTitle.text = story.title
            binding.heroTitle.textSize = rowSize(row.fontSize) + 4f
            binding.heroTitle.setTextColor(if (row.read) muted else onSurface)
            binding.heroTitle.setTypeface(Typeface.DEFAULT, if (row.read) Typeface.NORMAL else Typeface.BOLD)
            binding.heroSummary.visibility = if (story.summary.isBlank()) View.GONE else View.VISIBLE
            binding.heroSummary.text = story.summary
            binding.heroSrc.text = story.src
            binding.heroPoints.visibility = if (story.pts > 0) View.VISIBLE else View.GONE
            binding.heroPoints.text = "▲ ${story.pts}"
            binding.heroTime.text = timeAgo(context, story.time)

            binding.heroSave.setImageResource(if (row.saved) R.drawable.ic_bookmark else R.drawable.ic_bookmark_off)
            binding.heroSave.tint(if (row.saved) accent else muted)
            binding.heroSave.contentDescription =
                context.getString(if (row.saved) R.string.cd_bookmarked else R.string.cd_bookmark)
        }
    }

    inner class CardVH(private val binding: ItemCardBinding) : RecyclerView.ViewHolder(binding.root) {
        private var bound: Story? = null

        init {
            binding.cardCluster.setOnClickListener { bound?.let { listener.onCoverage(it) } }
            binding.root.setOnClickListener { bound?.let { listener.onOpen(it) } }
            binding.root.setOnLongClickListener {
                bound?.let { listener.onLongPress(it, binding.root) }
                true
            }
        }

        fun bind(row: FeedRow.CardRow) {
            val story = row.story
            bound = story
            val context = binding.root.context
            val theme = colors(context)
            val onSurface = theme.onSurface
            val muted = theme.muted
            val tint = theme.category(context, story.cat)

            binding.cardPlaceholder.text = story.src.uppercase()
            binding.cardPlaceholder.setTextColor(tint)
            bindPlaceholder(binding.cardPlaceholder, tint, context.dp(8f).toFloat())
            val heightKey = if (story.thumb.isBlank()) "52" else "92"
            if (binding.cardImageContainer.tag != heightKey) {
                binding.cardImageContainer.tag = heightKey
                binding.cardImageContainer.layoutParams = binding.cardImageContainer.layoutParams.apply {
                    height = context.dp(if (story.thumb.isBlank()) 52f else 92f)
                }
            }
            bindThumb(binding.cardImage, story.thumb)
            binding.cardCat.text = categoryLabel(context, story.cat)
            binding.cardCat.setTextColor(tint)
            binding.cardCluster.visibility = if (story.clusterCount > 1) View.VISIBLE else View.GONE
            binding.cardCluster.text = "+${story.clusterCount - 1}"
            binding.cardTitle.text = story.title
            binding.cardTitle.textSize = rowSize(row.fontSize) - 1f
            binding.cardTitle.setTextColor(if (row.read) muted else onSurface)
            binding.cardTitle.setTypeface(Typeface.DEFAULT, if (row.read) Typeface.NORMAL else Typeface.BOLD)
            binding.cardSrc.text = story.src
            binding.cardSaved.visibility = if (row.saved) View.VISIBLE else View.GONE
            binding.cardTime.text = timeAgo(context, story.time)
        }
    }

    inner class EmptyVH(private val binding: ItemEmptyBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(row: FeedRow.EmptyRow) {
            val context = binding.root.context
            binding.emptyText.text = row.text
            binding.emptyHint.visibility = if (row.hint.isBlank()) View.GONE else View.VISIBLE
            binding.emptyHint.text = row.hint
            binding.emptySecondary.visibility = View.GONE
            val action = row.action
            binding.emptyPrimary.visibility = if (action == null) View.GONE else View.VISIBLE
            if (action != null) {
                binding.emptyPrimary.text = when (action) {
                    "sources" -> context.getString(R.string.sources)
                    "retry" -> context.getString(R.string.try_again)
                    else -> context.getString(R.string.clear)
                }
                binding.emptyPrimary.setOnClickListener { listener.onEmptyAction(action) }
            }
        }
    }

    inner class EndVH(private val binding: ItemEndBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(row: FeedRow.EndRow) {
            binding.endText.text = row.text
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<FeedRow>() {
            override fun areItemsTheSame(oldItem: FeedRow, newItem: FeedRow): Boolean = when {
                oldItem is FeedRow.StoryRow && newItem is FeedRow.StoryRow ->
                    oldItem.story.id == newItem.story.id && oldItem.compact == newItem.compact
                oldItem is FeedRow.HeroRow && newItem is FeedRow.HeroRow ->
                    oldItem.story.id == newItem.story.id && oldItem.magazine == newItem.magazine
                oldItem is FeedRow.CardRow && newItem is FeedRow.CardRow ->
                    oldItem.story.id == newItem.story.id
                oldItem is FeedRow.SectionRow && newItem is FeedRow.SectionRow ->
                    oldItem.cat == newItem.cat
                else -> oldItem::class == newItem::class
            }

            override fun areContentsTheSame(oldItem: FeedRow, newItem: FeedRow): Boolean =
                oldItem == newItem
        }
    }
}
