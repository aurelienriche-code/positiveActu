package fr.positiveactu.app.data.network

import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RssFetcherImageTest {

    private val fetcher = RssFetcher(OkHttpClient())

    @Test
    fun `un lien de credit photo n'est pas pris pour une image`() {
        // Cas réel (Actualité Positive) : aucune image dans le flux, seulement un crédit
        // vers une page Wikimedia dont l'adresse finit par .jpg. L'article doit rester
        // sans image pour que l'og:image de la page soit recherchée.
        val html = """
            <p>Source : <a href="https://news.mongabay.com/2026/11/tigers/">Mongabay</a>
            / Photo : <a href="https://commons.wikimedia.org/wiki/File:Panthera_tigris_corbetti_090901.jpg">Accipiter</a></p>
        """.trimIndent()

        assertNull(fetcher.extractImageFromHtml(html))
    }

    @Test
    fun `une image entouree d'un lien garde son src`() {
        val html = """
            <a href="https://exemple.fr/wiki/File:Grand.jpg"><img src="https://exemple.fr/images/photo.jpg" alt=""></a>
        """.trimIndent()

        assertEquals("https://exemple.fr/images/photo.jpg", fetcher.extractImageFromHtml(html))
    }

    @Test
    fun `une image wordpress est toujours trouvee`() {
        val html = """<p><img class="wp-image" src="https://site.fr/wp-content/uploads/2026/12/tigre.png"></p>"""

        assertEquals("https://site.fr/wp-content/uploads/2026/12/tigre.png", fetcher.extractImageFromHtml(html))
    }
}
