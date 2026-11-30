package fr.positiveactu.app.data.repository

import fr.positiveactu.app.data.datasource.NewsDataSource
import fr.positiveactu.app.data.local.ArticleCacheStore
import fr.positiveactu.app.data.model.NewsArticle
import fr.positiveactu.app.data.model.NewsSource
import fr.positiveactu.app.data.network.ArticleContentFetcher
import fr.positiveactu.app.data.network.RssFetcher
import fr.positiveactu.app.data.network.TranslationManager
import fr.positiveactu.app.domain.ContentPolicy
import fr.positiveactu.app.domain.TranslationGlossary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/** Portion maximale du texte source traduite à la demande (le reste n'est jamais affiché). */
private const val MAX_TRANSLATION_SOURCE_CHARS = 1_500

/**
 * État du rafraîchissement réseau.
 * [isRefreshing] vaut `true` au démarrage, car un rafraîchissement est lancé dès l'init.
 * [lastRefreshFailed] passe à `true` quand aucun flux n'a pu être récupéré.
 */
data class RefreshState(
    val isRefreshing: Boolean = true,
    val lastRefreshFailed: Boolean = false
)

/**
 * Source unique des articles pour toute l'appli (écran et Flash 5 du matin).
 *
 * Instance unique créée par [fr.positiveactu.app.di.AppContainer] : [scope] vit
 * aussi longtemps que le processus, ce qui évite de créer (et de laisser fuir) un
 * scope par ViewModel. Rien n'est téléchargé à la création : l'appelant lance
 * [refreshArticles].
 */
class NewsRepository(
    private val rssFetcher: RssFetcher,
    private val contentFetcher: ArticleContentFetcher,
    private val cacheStore: ArticleCacheStore?,
    private val scope: CoroutineScope,
    private val sources: () -> List<NewsSource> = { NewsDataSource.activeSources }
) {
    private val _articles = MutableStateFlow<List<NewsArticle>>(emptyList())
    val articles: StateFlow<List<NewsArticle>> = _articles.asStateFlow()

    private val _refreshState = MutableStateFlow(RefreshState())
    val refreshState: StateFlow<RefreshState> = _refreshState.asStateFlow()

    /** Corps d'articles récupérés à la demande, conservés pour la session. */
    private val contentCache = ConcurrentHashMap<String, String>()

    /** Texte d'origine (avant traduction) des corps récupérés à la demande. */
    private val originalContentCache = ConcurrentHashMap<String, String>()

    private var refreshJob: Job? = null

    /** Affichage immédiat du dernier fil connu, lu sur disque dès la création. */
    private val cacheLoad: Job = scope.launch {
        val cached = cacheStore?.loadArticles().orEmpty()
        if (cached.isNotEmpty() && _articles.value.isEmpty()) {
            _articles.value = cached.map(::withCachedContent)
        }
    }

    /**
     * Rafraîchit le fil flux par flux : la liste est publiée dès le premier flux
     * reçu, puis enrichie au fur et à mesure. Un appel annule le rafraîchissement en
     * cours ; le [Job] retourné permet d'attendre la fin (Flash 5).
     */
    fun refreshArticles(): Job {
        refreshJob?.cancel()
        _refreshState.value = RefreshState(isRefreshing = true, lastRefreshFailed = false)
        return scope.launch {
            // Le rafraîchissement part du cache disque : on attend qu'il soit chargé.
            cacheLoad.join()
            // On part de la liste affichée (cache disque) : les sources pas encore
            // rafraîchies restent visibles pendant le chargement progressif.
            val accumulated = LinkedHashMap<String, NewsArticle>().apply {
                _articles.value.forEach { put(it.id, it) }
            }
            val refreshedSources = mutableSetOf<String>()
            try {
                rssFetcher.fetchRealArticlesStreaming(sources()).collect { batch ->
                    val sourcesInBatch = batch.map { it.source.id }.toSet()
                    sourcesInBatch.forEach { sourceId ->
                        if (refreshedSources.add(sourceId)) {
                            // Premier lot de cette source : les anciens articles sont périmés.
                            accumulated.entries.removeAll { it.value.source.id == sourceId }
                        }
                    }
                    batch.forEach { article ->
                        accumulated[article.id] = withCachedContent(article)
                    }
                    if (accumulated.isNotEmpty()) {
                        _articles.value = accumulated.values.toList()
                    }
                }
                if (accumulated.isNotEmpty()) {
                    cacheStore?.saveArticles(_articles.value)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Conserve la liste courante (cache ou rafraîchissement précédent).
            }
            // Un rafraîchissement remplacé par un plus récent ne doit pas publier son état.
            ensureActive()
            _refreshState.value = RefreshState(
                isRefreshing = false,
                lastRefreshFailed = refreshedSources.isEmpty()
            )
        }.also { refreshJob = it }
    }

    /**
     * Récupère le corps complet d'un article depuis sa page source.
     * Le texte est traduit si la source est en langue étrangère.
     * Retourne le meilleur texte disponible (page ou flux) ou `null` en cas d'échec.
     */
    suspend fun loadFullContent(article: NewsArticle): String? {
        contentCache[article.id]?.let { return it }

        val fetched = contentFetcher.fetchArticleText(article.sourceUrl, article.source)
            ?: return null
        val prepared = if (article.isTranslated) translateFetchedContent(article, fetched) else fetched

        if (prepared.length <= article.content.length) {
            contentCache[article.id] = article.content
            return article.content
        }

        contentCache[article.id] = prepared
        if (article.isTranslated) originalContentCache[article.id] = fetched
        _articles.value = _articles.value.map { current ->
            if (current.id == article.id) withCachedContent(current) else current
        }
        return prepared
    }

    private fun withCachedContent(article: NewsArticle): NewsArticle {
        val cached = contentCache[article.id] ?: return article
        if (cached.length <= article.content.length) return article
        return article.copy(
            content = cached,
            originalContent = originalContentCache[article.id] ?: article.originalContent
        )
    }

    /**
     * Traduit le corps récupéré depuis la page source. On ne traduit que la portion
     * réellement affichable pour éviter des dizaines d'appels ML Kit inutiles.
     */
    private suspend fun translateFetchedContent(article: NewsArticle, text: String): String {
        val maxSourceChars = if (article.source.requiresPartnerAuthorization) {
            Int.MAX_VALUE
        } else {
            MAX_TRANSLATION_SOURCE_CHARS
        }
        return try {
            val english = ContentPolicy.limitToExcerpt(text, maxSourceChars)
            val englishContext = "${article.originalTitle.orEmpty()}\n$english"
            TranslationGlossary.correct(TranslationManager.translateParagraphs(english), englishContext)
        } catch (e: Exception) {
            text
        }
    }
}
