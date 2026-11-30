package fr.positiveactu.app.data.network

import okhttp3.Cache
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.util.concurrent.TimeUnit

/** Marque une requête de page d'article (et non de flux), voir [HttpClientFactory]. */
object ArticlePageRequest

/** Ajoute la marque [ArticlePageRequest] à la requête. */
fun Request.Builder.asArticlePage(): Request.Builder = tag(ArticlePageRequest::class.java, ArticlePageRequest)

/**
 * Client HTTP unique de l'appli : pool de connexions partagé (flux, pages, images)
 * et cache disque.
 *
 * Politique de cache :
 *  - **flux** : on suit les en-têtes du serveur (ETag / Last-Modified donnent des
 *    réponses 304 légères), sans jamais servir une version périmée au rafraîchissement ;
 *  - **pages d'article** : un article publié ne change plus. Elles sont gardées
 *    [ARTICLE_PAGE_MAX_AGE_HOURS] h, même si le site l'interdit : la page téléchargée
 *    pour trouver l'image (og:image) resservira à l'ouverture de l'article, y compris
 *    hors connexion.
 */
object HttpClientFactory {

    const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36 PositiveActuApp"

    private const val CACHE_SIZE_BYTES = 30L * 1024 * 1024
    internal const val ARTICLE_PAGE_MAX_AGE_HOURS = 24L

    fun create(cacheDir: File): OkHttpClient = OkHttpClient.Builder()
        .cache(Cache(File(cacheDir, "http"), CACHE_SIZE_BYTES))
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .addInterceptor(DefaultHeadersInterceptor)
        .addNetworkInterceptor(ArticlePageCacheInterceptor)
        .build()

    private object DefaultHeadersInterceptor : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            val builder = request.newBuilder()
            if (request.header("User-Agent") == null) builder.header("User-Agent", USER_AGENT)
            if (request.header("Accept-Language") == null) {
                builder.header("Accept-Language", "fr-FR,fr;q=0.9,en;q=0.8")
            }
            return chain.proceed(builder.build())
        }
    }

    /** Réécrit les en-têtes de cache des réponses de pages d'article (voir la doc de la classe). */
    private object ArticlePageCacheInterceptor : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val response = chain.proceed(chain.request())
            val isArticlePage = chain.request().tag(ArticlePageRequest::class.java) != null
            if (!isArticlePage || !response.isSuccessful) return response
            return response.newBuilder()
                .removeHeader("Pragma")
                .removeHeader("Expires")
                .header("Cache-Control", "public, max-age=${TimeUnit.HOURS.toSeconds(ARTICLE_PAGE_MAX_AGE_HOURS)}")
                .build()
        }
    }
}
