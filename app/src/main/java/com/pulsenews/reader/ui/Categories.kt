package com.pulsenews.reader.ui

import android.content.Context
import androidx.core.content.ContextCompat
import com.pulsenews.reader.R

fun categoryLabel(context: Context, cat: String): String = when (cat) {
    "world" -> context.getString(R.string.world)
    "india" -> context.getString(R.string.india)
    "gujarat" -> context.getString(R.string.gujarat)
    "tech" -> context.getString(R.string.tech)
    "ai" -> context.getString(R.string.ai_cs)
    "economy" -> context.getString(R.string.economy)
    "environment" -> context.getString(R.string.environment)
    "auto" -> context.getString(R.string.auto_ev)
    "finance" -> context.getString(R.string.finance)
    "health" -> context.getString(R.string.health)
    "business" -> context.getString(R.string.business)
    "science" -> context.getString(R.string.science)
    "entertainment" -> context.getString(R.string.entertainment)
    "design" -> context.getString(R.string.design)
    "lifestyle" -> context.getString(R.string.lifestyle)
    else -> cat
}

fun categoryColor(context: Context, cat: String): Int {
    val res = when (cat) {
        "india" -> R.color.cat_india
        "gujarat" -> R.color.cat_gujarat
        "tech" -> R.color.cat_tech
        "ai" -> R.color.cat_ai
        "economy" -> R.color.cat_economy
        "environment" -> R.color.cat_environment
        "auto" -> R.color.cat_auto
        "finance" -> R.color.cat_finance
        "health" -> R.color.cat_health
        "business" -> R.color.cat_business
        "science" -> R.color.cat_science
        "entertainment" -> R.color.cat_entertainment
        "design" -> R.color.cat_design
        "lifestyle" -> R.color.cat_lifestyle
        else -> R.color.cat_world
    }
    return ContextCompat.getColor(context, res)
}

fun layoutIcon(layout: Int): Int = when (layout) {
    1 -> R.drawable.ic_view_module
    2 -> R.drawable.ic_view_agenda
    3 -> R.drawable.ic_view_headline
    else -> R.drawable.ic_view_list
}
