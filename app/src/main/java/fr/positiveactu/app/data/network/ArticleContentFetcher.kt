package fr.positiveactu.app.data.network

import fr.positiveactu.app.data.model.NewsSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

/** Taille maximale lue pour une page HTML : au-delà, on renonce (et rien n'est mis en cache). */
private const val MAX_HTML_BYTES = 1_500_000

/**
 * Récupère la page d'un article et en extrait le corps textuel.
 * Utilisé lorsque le flux RSS ne contient qu'un extrait.
 */
class ArticleContentFetcher(private val client: OkHttpClient) {

    suspend fun fetchArticleText(articleUrl: String, source: NewsSource): String? = withContext(Dispatchers.IO) {
        val html = fetchArticleHtml(client, articleUrl) ?: return@withContext null
        HtmlTextExtractor.extractArticleText(html, source.contentSelectors)
    }
}

/**
 * Télécharge le HTML d'une page d'article (mise en cache, voir [HttpClientFactory]).
 * Sans réseau, retombe sur la copie en cache si elle existe. Bloquant : à appeler sur IO.
 */
internal fun fetchArticleHtml(client: OkHttpClient, url: String): String? {
    val request = try {
        Request.Builder()
            .url(url)
            .header("Accept", "text/html,application/xhtml+xml;q=0.9,*/*;q=0.8")
            .asArticlePage()
            .build()
    } catch (e: IllegalArgumentException) {
        return null // URL invalide dans le flux.
    }
    return try {
        client.newCall(request).execute().use(::readHtml)
    } catch (e: IOException) {
        // Hors connexion : la page a peut-être déjà été téléchargée (recherche d'image).
        runCatching {
            val cachedOnly = request.newBuilder().cacheControl(CacheControl.FORCE_CACHE).build()
            client.newCall(cachedOnly).execute().use(::readHtml)
        }.getOrNull()
    }
}

private fun readHtml(response: Response): String? {
    if (!response.isSuccessful) return null
    val body = response.body ?: return null
    val bytes = body.byteStream().readBytesLimited(MAX_HTML_BYTES)
    if (bytes.isEmpty()) return null
    val charset = body.contentType()?.charset() ?: Charsets.UTF_8
    return String(bytes, charset)
}

private fun InputStream.readBytesLimited(limit: Int): ByteArray {
    val output = ByteArrayOutputStream(minOf(limit, 64 * 1024))
    val buffer = ByteArray(16 * 1024)
    var total = 0
    while (total < limit) {
        val read = read(buffer, 0, minOf(buffer.size, limit - total))
        if (read < 0) break
        output.write(buffer, 0, read)
        total += read
    }
    return output.toByteArray()
}
