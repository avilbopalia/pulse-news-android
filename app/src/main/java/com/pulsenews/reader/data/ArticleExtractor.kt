package com.pulsenews.reader.data

import com.pulsenews.reader.util.Diagnostics
import com.pulsenews.reader.util.cleanInlineText
import com.pulsenews.reader.util.upgradeHttps
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.URLEncoder

data class Extraction(val blocks: List<ArticleBlock>, val truncated: Boolean = false)

private val IMAGE_NUMBER_RE = Regex("(?i)^image \\d+$")
private val IMAGE_NUMBER_PREFIX_RE = Regex("^Image \\d+: ")
private val BLANK_LINE_RE = Regex("\n\\s*\n")
private val HASH_PREFIX_RE = Regex("^#+\\s*")
private val QUOTE_PREFIX_RE = Regex("^>\\s*")
private val HORIZONTAL_SPACE_RE = Regex("[ \\t]+")

/** Clean-reader extraction: local HTML parsing first, r.jina.ai markdown as fallback. */
class ArticleExtractor(private val network: Network) {

    suspend fun extract(url: String): Extraction {
        val target = upgradeHttps(url)
        var local = Extraction(emptyList())
        try {
            val response = network.get(
                target,
                headers = mapOf("Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"),
            )
            if (response.successful && response.body.isNotBlank() &&
                (response.contentType.contains("html", true) || response.body.trimStart().startsWith("<"))
            ) {
                local = withContext(Dispatchers.Default) { extractHtml(response.body, target) }
                if (textLength(local.blocks) >= 350) return local
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Diagnostics.warn("Extractor", "direct html fetch failed", e)
        }

        val selector = when {
            target.contains("thehindu.com") -> ".articlebodycontent"
            target.contains("sandesh.com") -> ".story"
            target.contains("hindustantimes.com") -> ".listElements"
            else -> "article, main"
        }
        val headers = mutableMapOf(
            "x-target-selector" to selector,
            "Accept" to "text/plain",
        )
        if (target.contains("thehindu.com")) headers["x-no-cache"] = "true"
        val encoded = URLEncoder.encode(target, "UTF-8")
        try {
            val jina = network.get("https://r.jina.ai/$encoded", headers)
            if (jina.successful) {
                val extracted = withContext(Dispatchers.Default) { parseJina(jina.body) }
                if (textLength(extracted.blocks) >= 120) return extracted
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Diagnostics.warn("Extractor", "extraction fallback failed", e)
        }
        try {
            val alternate = network.get("https://r.jina.ai/$encoded", mapOf("Accept" to "text/plain"))
            if (alternate.successful) {
                val extracted = withContext(Dispatchers.Default) { parseJina(alternate.body) }
                if (textLength(extracted.blocks) >= 80) return extracted
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Diagnostics.warn("Extractor", "extraction alternate fallback failed", e)
        }
        if (textLength(local.blocks) >= 60) return local
        throw IOException("article unavailable")
    }

    private fun textLength(blocks: List<ArticleBlock>): Int =
        blocks.filter { it.type != ArticleBlockType.IMAGE }.sumOf { it.text.length }

    // ---------- Direct HTML extraction ----------

    private val boilerplate = Regex(
        "^(skip to|advertisement|sign in|log in|login|subscribe|support the|most read|most popular|" +
            "read more|related\\b|play live|listen\\b|watch\\b|newsletter|cookie\\b|follow us|" +
            "download the app|terms of|privacy\\b|share\\b|also read|trending|explore|topics)",
        RegexOption.IGNORE_CASE,
    )

    fun extractHtml(html: String, baseUrl: String): Extraction {
        val doc = Jsoup.parse(html, baseUrl)
        doc.select(
            "script,style,noscript,nav,aside,header,footer,form,iframe,button,svg," +
                ".comments,.comment,.share,.sharedaddy,.related,.newsletter,.subscribe," +
                ".advertisement,.ads,.social,.navigation,.breadcrumb,.tags," +
                ".aboutAuthorSlider,.aboutAuthorSliderCard,.about-author,.author-bio,.author-box"
        ).remove()

        val selectors = when {
            baseUrl.contains("thehindu.com") -> listOf(".articlebodycontent", "article", "main")
            baseUrl.contains("sandesh.com") -> listOf(".story", "article", "main")
            baseUrl.contains("hindustantimes.com") -> listOf(".listElements", ".detailPage.mainStory", "main")
            else -> listOf(
                "[itemprop=articleBody]", "article", "main", ".article-body", ".story-body",
                ".post-content", ".entry-content", ".article-content", ".story", "#content", ".content",
            )
        }
        var best: Element? = null
        var bestScore = 0
        for (selector in selectors) {
            for (candidate in doc.select(selector)) {
                val score = candidate.select("p").sumOf { it.text().length }
                if (score > bestScore) {
                    bestScore = score
                    best = candidate
                }
            }
            if (bestScore >= 600) break
        }
        val root = best ?: doc.body() ?: return Extraction(emptyList())

        val blocks = mutableListOf<ArticleBlock>()
        val seen = HashSet<String>()
        var textBlocks = 0
        var truncated = false
        var images = 0

        fun addText(text: String, type: Int) {
            if (textBlocks >= 48) {
                truncated = true
                return
            }
            val cleaned = if (type == ArticleBlockType.CODE) text.trim() else cleanInlineText(text)
            if (cleaned.isBlank()) return
            if (type == ArticleBlockType.PARAGRAPH && cleaned.length < 25) return
            if (type == ArticleBlockType.PARAGRAPH && boilerplate.containsMatchIn(cleaned)) return
            if (type == ArticleBlockType.HEADING && cleaned.length < 3) return
            if (!seen.add(type.toString() + cleaned)) return
            blocks.add(ArticleBlock(type = type, text = cleaned))
            textBlocks++
        }

        fun resolveSrcSetUrl(srcset: String): String {
            val candidate = srcset.split(',').lastOrNull()?.trim()?.split(' ')?.firstOrNull().orEmpty()
            if (candidate.isBlank()) return ""
            return try {
                java.net.URI(baseUrl).resolve(candidate).toString()
            } catch (_: Exception) {
                candidate
            }
        }

        fun addImage(element: Element, caption: String = "", preferredUrl: String = "") {
            if (images >= 12) return
            if (element.attr("width") == "1" || element.attr("height") == "1") return
            var url = preferredUrl
            if (url.isBlank()) url = element.absUrl("src")
            if (url.isBlank()) url = element.absUrl("data-src")
            if (url.isBlank()) url = element.absUrl("data-lazy-src")
            if (url.isBlank()) {
                val srcset = element.attr("srcset")
                if (srcset.isNotBlank()) url = resolveSrcSetUrl(srcset)
            }
            val clean = sanitizeImageUrl(url)
            if (clean.isBlank() || !seen.add("img$clean")) return
            val cap = cleanInlineText(caption.ifBlank { element.attr("alt") }).let {
                if (it.equals("image", true) || it.matches(IMAGE_NUMBER_RE)) "" else it
            }
            blocks.add(ArticleBlock(ArticleBlockType.IMAGE, imageUrl = clean, caption = cap))
            images++
        }

        val elements = root.select("p,h2,h3,h4,blockquote,pre,figure,img")
        for (element in elements) {
            if (textBlocks >= 48) {
                truncated = true
                break
            }
            when (element.tagName().lowercase()) {
                "p" -> {
                    if (element.parents().any { it.tagName().equals("blockquote", true) || it.tagName().equals("pre", true) }) continue
                    val linkText = element.select("a").text().length
                    if (linkText > element.text().length * 0.8 && element.text().length < 220) continue
                    addText(element.text(), ArticleBlockType.PARAGRAPH)
                }
                "h2", "h3", "h4" -> addText(element.text(), ArticleBlockType.HEADING)
                "blockquote" -> addText(element.text(), ArticleBlockType.QUOTE)
                "pre" -> addText(element.wholeText(), ArticleBlockType.CODE)
                "figure" -> {
                    val img = element.select("img").firstOrNull()
                    if (img != null) {
                        val sourceUrl = element.select("picture > source[srcset]").firstNotNullOfOrNull { source ->
                            if (source.attr("type").contains("avif", ignoreCase = true)) null
                            else sanitizeImageUrl(resolveSrcSetUrl(source.attr("srcset"))).takeIf { it.isNotBlank() }
                        }.orEmpty()
                        addImage(img, element.select("figcaption").text(), preferredUrl = sourceUrl)
                    }
                }
                "img" -> {
                    if (element.parents().none { it.tagName().equals("figure", true) }) addImage(element)
                }
            }
        }
        return Extraction(blocks, truncated)
    }

    // ---------- Jina markdown fallback ----------

    private val markdownImage = Regex("!\\[([^\\]]*)\\]\\(([^)\\s]+)[^)]*\\)")
    private val markdownLink = Regex("!?\\[([^\\]]*)\\]\\(([^)\\s]*)[^)]*\\)")

    fun parseJina(markdown: String): Extraction {
        val marker = "Markdown Content:"
        val body = if (markdown.contains(marker)) {
            markdown.substringAfter(marker).trim()
        } else markdown.trim()
        if (body.isBlank()) return Extraction(emptyList())
        val paragraphs = body.replace("\r", "").split(BLANK_LINE_RE)
            .map { it.trim() }.filter { it.isNotBlank() }
        val blocks = mutableListOf<ArticleBlock>()
        var images = 0
        paragraphs.take(48).forEach { paragraph ->
            markdownImage.findAll(paragraph).take(2).forEach { match ->
                if (images >= 12) return@forEach
                val url = sanitizeImageUrl(match.groupValues[2])
                if (url.isBlank()) return@forEach
                var caption = cleanInlineText(match.groupValues[1]).replace(IMAGE_NUMBER_PREFIX_RE, "")
                if (caption.matches(IMAGE_NUMBER_RE)) caption = ""
                blocks.add(ArticleBlock(ArticleBlockType.IMAGE, imageUrl = url, caption = caption))
                images++
            }
            val type = when {
                paragraph.startsWith("```") -> ArticleBlockType.CODE
                paragraph.startsWith(">") -> ArticleBlockType.QUOTE
                paragraph.startsWith("#") -> ArticleBlockType.HEADING
                else -> ArticleBlockType.PARAGRAPH
            }
            if (type == ArticleBlockType.CODE) {
                val code = paragraph.replace("```", "").trim()
                if (code.isNotBlank()) blocks.add(ArticleBlock(ArticleBlockType.CODE, text = code))
                return@forEach
            }
            var text = paragraph.replace(markdownImage, "")
            text = markdownLink.replace(text) { it.groupValues[1] }
            text = text.replace("**", "").replace("__", "").replace("~~", "")
            val lines = text.lines().map { line ->
                when {
                    line.trimStart().startsWith("#") -> line.trim().replace(HASH_PREFIX_RE, "")
                    line.trimStart().startsWith("- ") || line.trimStart().startsWith("* ") ->
                        "• " + line.trimStart().substring(2)
                    type == ArticleBlockType.QUOTE -> line.replace(QUOTE_PREFIX_RE, "")
                    else -> line
                }
            }
            val cleaned = lines.joinToString("\n") { it.replace(HORIZONTAL_SPACE_RE, " ").trim() }.trim()
            if (cleaned.isBlank()) return@forEach
            if (type == ArticleBlockType.PARAGRAPH &&
                (cleaned.length < 25 || boilerplate.containsMatchIn(cleaned))
            ) return@forEach
            blocks.add(ArticleBlock(type, text = cleaned))
        }
        return Extraction(blocks, paragraphs.size > 48)
    }
}
