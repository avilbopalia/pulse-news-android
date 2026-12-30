package com.pulsenews.reader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArticleExtractorTest {
    private val extractor = ArticleExtractor(Network())

    @Test
    fun extractsHindustanTimesStoryAndLeadImageInsteadOfAuthorCard() {
        val leadDesktop = "https://www.hindustantimes.com/ht-img/img/2026/12/26/960x540/manpreet_photo.jpg"
        val leadMobile = "https://www.hindustantimes.com/ht-img/img/2026/12/26/400x225/manpreet_photo.jpg"
        val authorAvatar = "https://www.hindustantimes.com/ht-img/img/2026/06/29/original/ht-news-desk_123.png"
        val authorBio = "Follow the latest breaking news, major developments and agenda-setting stories from India and around the world. ".repeat(12)
        val html = """
            <html><body>
            <main class="container">
              <div class="detailPage mainStory">
                <h1 class="artTitle">Indian-origin man missing in Canada</h1>
                <div class="bylineAvatars"><img src="$authorAvatar" alt="HT News Desk" width="32" height="32"/></div>
                <div class="listElements">
                  <div class="artContent">
                    <div class="storyParagraphFigure">
                      <p class="content">The local Canadian police on Tuesday issued an appeal seeking the public's help in locating a missing 30-year-old man.</p>
                      <figure class="artImage leadImage">
                        <picture class="leadImageClass">
                          <source media="(min-width:768px)" srcSet="$leadDesktop" alt="Manpreet Singh"/>
                          <img src="$leadMobile" alt="Manpreet Singh" width="360" height="202"/>
                        </picture>
                        <figcaption><span>Manpreet Singh was last seen in Halifax</span><button type="button">more</button></figcaption>
                      </figure>
                    </div>
                    <p class="content">Police added that his car, a black Honda Civic, was found in Shad Bay on December 22.</p>
                  </div>
                </div>
                <section class="aboutAuthorSlider singleAuthor">
                  <article class="aboutAuthorSliderCard">
                    <img src="$authorAvatar" alt="HT News Desk" width="48" height="48"/>
                    <h3>HT News Desk</h3>
                    <p class="aboutAuthorSliderBio">$authorBio</p>
                  </article>
                </section>
              </div>
            </main>
            </body></html>
        """.trimIndent()

        val result = extractor.extractHtml(
            html,
            "https://www.hindustantimes.com/india-news/indianorigin-man-missing-101798277382702.html",
        )

        val images = result.blocks.filter { it.type == ArticleBlockType.IMAGE }
        val text = result.blocks.filter { it.type != ArticleBlockType.IMAGE }.joinToString("\n") { it.text }

        assertEquals(listOf(leadDesktop), images.map { it.imageUrl })
        assertEquals("Manpreet Singh was last seen in Halifax", images.single().caption)
        assertTrue(text.contains("missing 30-year-old man"))
        assertTrue(text.contains("black Honda Civic"))
        assertFalse(text.contains("HT News Desk"))
        assertFalse(text.contains("Follow the latest breaking news"))
    }

    @Test
    fun stripsAboutAuthorArticleCardOnGenericSites() {
        val bio = "Author biography sentence describing decades of journalism experience. ".repeat(15)
        val html = """
            <html><body>
            <main>
              <p>This is the real article body paragraph explaining what happened in the city today with full detail.</p>
              <p>Second paragraph adds eyewitness testimony and official response from local authorities on Tuesday.</p>
              <article class="aboutAuthorSliderCard">
                <img src="https://example.com/author-headshot.jpg" alt="Desk Author"/>
                <p>$bio</p>
              </article>
            </main>
            </body></html>
        """.trimIndent()

        val result = extractor.extractHtml(html, "https://example.com/news/story")
        val text = result.blocks.joinToString("\n") { it.text }
        val images = result.blocks.filter { it.type == ArticleBlockType.IMAGE }

        assertTrue(text.contains("real article body paragraph"))
        assertFalse(text.contains("Author biography sentence"))
        assertTrue(images.isEmpty())
    }
}
