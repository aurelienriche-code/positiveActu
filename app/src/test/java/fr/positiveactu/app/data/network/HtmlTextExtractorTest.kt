package fr.positiveactu.app.data.network

import fr.positiveactu.app.data.datasource.NewsDataSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HtmlTextExtractorTest {

    private fun selectors(sourceId: String) =
        NewsDataSource.SOURCES.first { it.id == sourceId }.contentSelectors

    private fun fixture(name: String): String =
        checkNotNull(javaClass.classLoader?.getResourceAsStream("fixtures/$name")) {
            "Fixture manquante : $name"
        }.bufferedReader().use { it.readText() }

    // ---------------------------------------------------------------------
    // Extraction du corps d'un article
    // ---------------------------------------------------------------------

    @Test
    fun `loptimisme conserve les paragraphes et retire le boilerplate`() {
        val text = HtmlTextExtractor.extractArticleText(
            fixture("loptimisme_article.html"),
            selectors("loptimisme")
        )

        assertNotNull(text)
        text!!
        assertTrue(text.contains("Il existe une manière de travailler"))
        assertTrue(text.contains("La maison que vous habitez"))
        assertTrue("Les paragraphes doivent être séparés", text.contains("\n\n"))
        assertFalse(text.contains("<p"))
        assertFalse(text.contains("appeared first on"))
        assertTrue("Corps trop court : ${text.length}", text.length > 2000)
    }

    @Test
    fun `positivr selectionne le conteneur principal sans les publicites`() {
        val text = HtmlTextExtractor.extractArticleText(
            fixture("positivr_article.html"),
            selectors("positivr")
        )

        assertNotNull(text)
        text!!
        assertTrue(text.contains("jardiniers amateurs"))
        assertTrue(text.contains("bombe à retardement biologique"))
        assertFalse(text.contains("data-actirise-slot"))
        assertFalse(text.contains("Partager"))
    }

    @Test
    fun `goodnewsnetwork conserve le corps et retire le pied de flux`() {
        val text = HtmlTextExtractor.extractArticleText(
            fixture("gnn_article.html"),
            selectors("goodnewsnetwork")
        )

        assertNotNull(text)
        text!!
        assertTrue(text.contains("Imani"))
        assertTrue(text.contains("St. Jude"))
        assertFalse(text.contains("appeared first on"))
        assertFalse(text.contains("The post"))
    }

    @Test
    fun `lemediapositif utilise son conteneur dedie`() {
        val text = HtmlTextExtractor.extractArticleText(
            fixture("lemediapositif_article.html"),
            selectors("lemediapositif")
        )

        assertNotNull(text)
        text!!
        assertTrue(text.contains("Fox Friday"))
        assertTrue(text.contains("Green-Got"))
        assertFalse(text.contains("<p"))
    }

    @Test
    fun `actualitepositive extrait le corps de l'article`() {
        val text = HtmlTextExtractor.extractArticleText(
            fixture("actualitepositive_article.html"),
            selectors("actualitepositive")
        )

        assertNotNull(text)
        text!!
        assertTrue(text.contains("Maui"))
        assertTrue(text.contains("Treecovery"))
        assertFalse(text.contains("est apparu en premier sur"))
    }

    @Test
    fun `une source inconnue retombe sur les selecteurs generiques`() {
        val text = HtmlTextExtractor.extractArticleText(
            fixture("loptimisme_article.html"),
            emptyList()
        )

        assertNotNull(text)
        assertTrue(text!!.contains("Il existe une manière de travailler"))
    }

    @Test
    fun `une page sans conteneur credible retourne null`() {
        val html = "<html><body><p>Texte trop court.</p></body></html>"
        assertNull(HtmlTextExtractor.extractArticleText(html, selectors("positivr")))
    }

    @Test
    fun `un html vide retourne null`() {
        assertNull(HtmlTextExtractor.extractArticleText("", selectors("positivr")))
        assertNull(HtmlTextExtractor.extractArticleText("   ", selectors("positivr")))
    }

    // ---------------------------------------------------------------------
    // Nettoyage du HTML des flux RSS
    // ---------------------------------------------------------------------

    @Test
    fun `cleanHtml conserve les paragraphes du content encoded`() {
        val text = HtmlTextExtractor.cleanHtml(fixture("feed_loptimisme_content.html"))

        assertTrue(text.contains("Le charpentier a fait un calcul rationnel"))
        assertTrue(text.contains("Vivre avec intention"))
        assertTrue(text.contains("\n\n"))
        assertFalse(text.contains("<p"))
        assertTrue(text.endsWith("textes inspirants."))
    }

    @Test
    fun `cleanHtml retire le pied de flux et le marqueur de troncature`() {
        val text = HtmlTextExtractor.cleanHtml(fixture("feed_gnn_description.html"))

        assertTrue(text.contains("St. Jude"))
        assertFalse(text.contains("appeared first on"))
        assertFalse(text.contains("The post"))
        assertFalse(text.contains("[…]"))
        assertTrue("La troncature doit rester visible", text.trimEnd().endsWith("…"))
    }

    @Test
    fun `cleanHtml retire le pied de flux francais`() {
        val text = HtmlTextExtractor.cleanHtml(fixture("feed_actualitepositive_description.html"))

        assertTrue(text.contains("Maui"))
        assertFalse(text.contains("est apparu en premier sur"))
        assertFalse(text.contains("L'article"))
    }

    @Test
    fun `cleanHtml decode les entites et garde le texte des liens`() {
        val html = "<p>Une <a href=\"https://exemple.fr\">belle initiative</a> &amp; des bénévoles.</p>"
        val text = HtmlTextExtractor.cleanHtml(html)

        assertEquals("Une belle initiative & des bénévoles.", text)
    }

    @Test
    fun `cleanHtml gere les chaines vides`() {
        assertEquals("", HtmlTextExtractor.cleanHtml(""))
        assertEquals("", HtmlTextExtractor.cleanHtml("   "))
    }
}
