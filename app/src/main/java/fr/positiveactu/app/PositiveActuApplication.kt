package fr.positiveactu.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import fr.positiveactu.app.di.AppContainer

class PositiveActuApplication : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    /**
     * Coil réutilise le client HTTP de l'appli (connexions et en-têtes partagés),
     * sans son cache HTTP : Coil a déjà son propre cache disque d'images.
     */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .okHttpClient { container.httpClient.newBuilder().cache(null).build() }
        .build()
}
