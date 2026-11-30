package fr.positiveactu.app.di

import android.content.Context
import fr.positiveactu.app.data.local.ArticleCacheStore
import fr.positiveactu.app.data.local.FavoritesStore
import fr.positiveactu.app.data.network.ArticleContentFetcher
import fr.positiveactu.app.data.network.HttpClientFactory
import fr.positiveactu.app.data.network.RssFetcher
import fr.positiveactu.app.data.repository.LocationRepository
import fr.positiveactu.app.data.repository.NewsRepository
import fr.positiveactu.app.notification.FlashNotifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient

/**
 * Injection de dépendances manuelle : chaque objet partagé est créé une seule fois,
 * à la première utilisation, et vit aussi longtemps que le processus.
 *
 * L'écran et le Flash 5 du matin utilisent ainsi les mêmes instances (mêmes favoris,
 * même ville, même fil en mémoire). Pour un test, on construit les classes
 * directement avec leurs dépendances.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    /** Travaux qui doivent survivre à un écran (rafraîchissement, sauvegarde du cache). */
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val httpClient: OkHttpClient by lazy { HttpClientFactory.create(appContext.cacheDir) }

    val newsRepository: NewsRepository by lazy {
        NewsRepository(
            rssFetcher = RssFetcher(httpClient),
            contentFetcher = ArticleContentFetcher(httpClient),
            cacheStore = ArticleCacheStore(appContext),
            scope = applicationScope
        )
    }

    val locationRepository: LocationRepository by lazy { LocationRepository(appContext) }

    val favoritesStore: FavoritesStore by lazy { FavoritesStore(appContext) }

    val flashNotifications: FlashNotifications by lazy { FlashNotifications(appContext) }
}
