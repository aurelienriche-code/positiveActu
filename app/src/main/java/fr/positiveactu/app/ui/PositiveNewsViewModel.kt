package fr.positiveactu.app.ui

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.positiveactu.app.PositiveActuApplication
import fr.positiveactu.app.R
import fr.positiveactu.app.data.datasource.NewsDataSource
import fr.positiveactu.app.data.local.FavoritesStore
import fr.positiveactu.app.data.model.NewsArticle
import fr.positiveactu.app.data.repository.LocationRepository
import fr.positiveactu.app.data.repository.NewsRepository
import fr.positiveactu.app.data.repository.UserLocation
import fr.positiveactu.app.domain.ContentPolicy
import fr.positiveactu.app.domain.DetectedPlace
import fr.positiveactu.app.domain.FeedFilter
import fr.positiveactu.app.domain.FeedFilters
import fr.positiveactu.app.domain.FilterOptions
import fr.positiveactu.app.domain.usecase.GetPrioritizedNewsUseCase
import fr.positiveactu.app.notification.FlashNotifications
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class FeedUiState(
    /** Articles affichés, après application du filtre. */
    val articles: List<NewsArticle> = emptyList(),
    /** Fil complet trié, sans filtre (sert au Flash 5 et aux choix de filtres). */
    val feedArticles: List<NewsArticle> = emptyList(),
    val favorites: List<NewsArticle> = emptyList(),
    val filter: FeedFilter = FeedFilter.All,
    val filterOptions: FilterOptions = FilterOptions(emptyList(), emptyList()),
    /** Rafraîchissement réseau en cours (chargement initial ou pull-to-refresh). */
    val isRefreshing: Boolean = true,
    /** Le dernier rafraîchissement n'a pu joindre aucun flux. */
    val lastRefreshFailed: Boolean = false,
    val userLocation: UserLocation = LocationRepository.DEFAULT_LOCATION
) {
    val favoriteIds: Set<String> = favorites.mapTo(HashSet()) { it.id }

    /** Premier chargement : rien à afficher encore, mais une requête est en cours. */
    val isInitialLoading: Boolean
        get() = feedArticles.isEmpty() && isRefreshing && filter != FeedFilter.Favorites

    /** Cherche aussi dans les favoris : un favori peut avoir quitté le fil. */
    fun findArticle(articleId: String): NewsArticle? =
        feedArticles.firstOrNull { it.id == articleId } ?: favorites.firstOrNull { it.id == articleId }
}
data class ArticleDetailState(
    val isLoading: Boolean = false,
    val content: String? = null,
    val hasError: Boolean = false
)

/** Dépendances fournies par [fr.positiveactu.app.di.AppContainer] via [Factory]. */
class PositiveNewsViewModel(
    private val newsRepository: NewsRepository,
    private val locationRepository: LocationRepository,
    private val favoritesStore: FavoritesStore,
    private val flashNotifications: FlashNotifications,
    private val getPrioritizedNewsUseCase: GetPrioritizedNewsUseCase = GetPrioritizedNewsUseCase()
) : ViewModel() {

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as PositiveActuApplication).container
                PositiveNewsViewModel(
                    newsRepository = container.newsRepository,
                    locationRepository = container.locationRepository,
                    favoritesStore = container.favoritesStore,
                    flashNotifications = container.flashNotifications
                )
            }
        }
    }

    /** Filtre choisi par l'utilisateur (non persisté : le fil s'ouvre toujours sur « Tout »). */
    private val selectedFilter = MutableStateFlow<FeedFilter>(FeedFilter.All)

    private val _uiState = MutableStateFlow(FeedUiState())
    val uiState: StateFlow<FeedUiState> = _uiState.asStateFlow()

    private val _detailStates = MutableStateFlow<Map<String, ArticleDetailState>>(emptyMap())
    val detailStates: StateFlow<Map<String, ArticleDetailState>> = _detailStates.asStateFlow()

    /** Recherche de la position GPS en cours. */
    private val _isLocating = MutableStateFlow(false)
    val isLocating: StateFlow<Boolean> = _isLocating.asStateFlow()

    /** Messages ponctuels à afficher en snackbar (ressources texte). */
    private val _messages = MutableSharedFlow<Int>(extraBufferCapacity = 1)
    val messages: SharedFlow<Int> = _messages.asSharedFlow()

    private fun showMessage(@StringRes message: Int) {
        _messages.tryEmit(message)
    }

    init {
        observeData()
        // Le cache disque s'affiche tout de suite ; le réseau complète en arrière-plan.
        newsRepository.refreshArticles()
        // « Ma position » choisie lors d'une session précédente : on la réactualise.
        if (locationRepository.prefersGps && locationRepository.hasLocationPermission()) {
            useGpsLocation(silent = true)
        }
    }

    private fun observeData() {
        viewModelScope.launch {
            combine(
                newsRepository.articles,
                newsRepository.refreshState,
                locationRepository.userLocation,
                favoritesStore.favorites,
                selectedFilter
            ) { articles, refreshState, location, favorites, requestedFilter ->
                val feed = getPrioritizedNewsUseCase(articles, location)
                val options = FeedFilters.options(feed, NewsDataSource.SOURCES)
                // Pendant un chargement, la liste est incomplète : on ne réinitialise pas le filtre.
                val filter = if (refreshState.isRefreshing) {
                    requestedFilter
                } else {
                    FeedFilters.sanitize(requestedFilter, options)
                }
                FeedUiState(
                    articles = FeedFilters.apply(filter, feed, favorites),
                    feedArticles = feed,
                    favorites = favorites,
                    filter = filter,
                    filterOptions = options,
                    isRefreshing = refreshState.isRefreshing,
                    lastRefreshFailed = refreshState.lastRefreshFailed,
                    userLocation = location
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    fun selectFilter(filter: FeedFilter) {
        selectedFilter.value = filter
    }

    fun toggleFavorite(article: NewsArticle) {
        favoritesStore.toggle(article)
    }

    /**
     * Charge le corps complet de l'article si le flux ne fournit qu'un extrait.
     * [force] relance l'appel réseau (bouton « Réessayer »).
     */
    fun loadArticleDetail(article: NewsArticle, force: Boolean = false) {
        val current = _detailStates.value[article.id]
        if (!force) {
            if (!ContentPolicy.shouldFetchFullContent(article.content.length, article.source.requiresPartnerAuthorization)) return
            if (current?.isLoading == true || current?.content != null) return
        }

        _detailStates.value = _detailStates.value + (article.id to ArticleDetailState(isLoading = true))
        viewModelScope.launch {
            val content = newsRepository.loadFullContent(article)
            val state = ArticleDetailState(
                isLoading = false,
                content = content,
                hasError = content == null
            )
            _detailStates.value = _detailStates.value + (article.id to state)
        }
    }

    fun refresh() {
        newsRepository.refreshArticles()
    }

    private val _isFlashNotificationEnabled = MutableStateFlow(flashNotifications.isEnabled())
    val isFlashNotificationEnabled: StateFlow<Boolean> = _isFlashNotificationEnabled.asStateFlow()

    /** Faux si la permission de notification manque : l'écran doit d'abord la demander. */
    fun canPostNotifications(): Boolean = flashNotifications.canPostNotifications()

    fun setFlashNotificationEnabled(enabled: Boolean) {
        if (enabled) flashNotifications.enable() else flashNotifications.disable()
        _isFlashNotificationEnabled.value = enabled
        if (enabled) showMessage(R.string.flash_enabled_confirmation)
    }

    private val _flashMinuteOfDay = MutableStateFlow(flashNotifications.minuteOfDay())

    /** Heure d'envoi du Flash 5, en minutes depuis minuit. */
    val flashMinuteOfDay: StateFlow<Int> = _flashMinuteOfDay.asStateFlow()

    fun setFlashMinuteOfDay(minuteOfDay: Int) {
        flashNotifications.setMinuteOfDay(minuteOfDay)
        _flashMinuteOfDay.value = minuteOfDay
    }

    fun onNotificationPermissionDenied() {
        showMessage(R.string.flash_permission_denied)
    }

    fun hasLocationPermission(): Boolean = locationRepository.hasLocationPermission()

    /** À appeler une fois la permission de localisation accordée. */
    fun useGpsLocation(silent: Boolean = false) {
        if (_isLocating.value) return
        _isLocating.value = true
        viewModelScope.launch {
            val success = locationRepository.updateLocationFromGps()
            _isLocating.value = false
            if (!success && !silent) {
                showMessage(R.string.location_not_found)
            }
        }
    }

    fun onLocationPermissionDenied() {
        showMessage(R.string.location_permission_denied)
    }

    fun selectCity(city: DetectedPlace) {
        locationRepository.setManualCity(city.latitude, city.longitude, city.name)
    }
}
