package fr.positiveactu.app.ui.navigation

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import fr.positiveactu.app.data.datasource.NewsDataSource
import fr.positiveactu.app.data.model.NewsArticle
import fr.positiveactu.app.ui.ArticleDetailState
import fr.positiveactu.app.ui.about.AboutScreen
import fr.positiveactu.app.ui.PositiveNewsViewModel
import fr.positiveactu.app.ui.detail.DetailScreen
import fr.positiveactu.app.ui.feed.FeedScreen
import fr.positiveactu.app.ui.location.CityPickerSheet

/** Argument de navigation portant l'identifiant de l'article. */
private const val ARG_ARTICLE_ID = "articleId"

sealed class Screen(val route: String) {
    object Feed : Screen("feed")
    object About : Screen("about")

    /** L'identifiant de l'article est passé dans la route : il survit à la mort du processus. */
    object Detail : Screen("detail/{$ARG_ARTICLE_ID}") {
        fun createRoute(articleId: String) = "detail/${Uri.encode(articleId)}"
    }
}

@Composable
fun AppNavigation(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    viewModel: PositiveNewsViewModel = viewModel(factory = PositiveNewsViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsState()
    val detailStates by viewModel.detailStates.collectAsState()
    val isLocating by viewModel.isLocating.collectAsState()
    var showCityPicker by rememberSaveable { mutableStateOf(false) }

    // La localisation approximative suffit : on ne demande pas la position précise.
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.useGpsLocation() else viewModel.onLocationPermissionDenied()
    }

    val isFlashNotificationEnabled by viewModel.isFlashNotificationEnabled.collectAsState()
    val flashMinuteOfDay by viewModel.flashMinuteOfDay.collectAsState()
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.setFlashNotificationEnabled(true) else viewModel.onNotificationPermissionDenied()
    }
    val onFlashNotificationToggle: (Boolean) -> Unit = { enabled ->
        when {
            !enabled -> viewModel.setFlashNotificationEnabled(false)
            viewModel.canPostNotifications() -> viewModel.setFlashNotificationEnabled(true)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            // Avant Android 13 : notifications coupées dans les réglages système.
            else -> viewModel.onNotificationPermissionDenied()
        }
    }

    if (showCityPicker) {
        CityPickerSheet(
            current = uiState.userLocation,
            isLocating = isLocating,
            onUseMyLocation = {
                showCityPicker = false
                if (viewModel.hasLocationPermission()) {
                    viewModel.useGpsLocation()
                } else {
                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            },
            onCitySelected = { city ->
                viewModel.selectCity(city)
                showCityPicker = false
            },
            onDismiss = { showCityPicker = false }
        )
    }

    NavHost(
        navController = navController,
        startDestination = Screen.Feed.route,
        modifier = modifier
    ) {
        composable(Screen.Feed.route) {
            FeedScreen(
                articles = uiState.articles,
                flashArticles = uiState.feedArticles.take(5),
                filter = uiState.filter,
                filterOptions = uiState.filterOptions,
                favoriteIds = uiState.favoriteIds,
                onFilterSelected = viewModel::selectFilter,
                onToggleFavorite = viewModel::toggleFavorite,
                userLocation = uiState.userLocation,
                isInitialLoading = uiState.isInitialLoading,
                isRefreshing = uiState.isRefreshing,
                lastRefreshFailed = uiState.lastRefreshFailed,
                onArticleClick = { article ->
                    navController.navigate(Screen.Detail.createRoute(article.id))
                },
                isLocating = isLocating,
                messages = viewModel.messages,
                onLocationClick = { showCityPicker = true },
                isFlashNotificationEnabled = isFlashNotificationEnabled,
                onFlashNotificationToggle = onFlashNotificationToggle,
                flashMinuteOfDay = flashMinuteOfDay,
                onFlashTimeSelected = viewModel::setFlashMinuteOfDay,
                onRefresh = {
                    viewModel.refresh()
                },
                onAboutClick = { navController.navigate(Screen.About.route) }
            )
        }

        composable(Screen.About.route) {
            AboutScreen(
                sources = NewsDataSource.activeSources,
                onBackClick = { navController.popBackStack() }
            )
        }

        composable(
            route = Screen.Detail.route,
            arguments = listOf(navArgument(ARG_ARTICLE_ID) { type = NavType.StringType })
        ) { backStackEntry ->
            val articleId = backStackEntry.arguments?.getString(ARG_ARTICLE_ID).orEmpty()

            // On garde le dernier article connu : un rafraîchissement du fil pendant la
            // lecture ne doit pas fermer l'écran si l'article a quitté la liste.
            val foundArticle = uiState.findArticle(articleId)
            val lastKnownArticle = remember(articleId) { mutableStateOf<NewsArticle?>(null) }
            SideEffect {
                if (foundArticle != null) lastKnownArticle.value = foundArticle
            }
            val article = foundArticle ?: lastKnownArticle.value

            when {
                article != null -> {
                    LaunchedEffect(article.id) {
                        viewModel.loadArticleDetail(article)
                    }
                    DetailScreen(
                        article = article,
                        isFavorite = article.id in uiState.favoriteIds,
                        onToggleFavorite = { viewModel.toggleFavorite(article) },
                        detailState = detailStates[article.id] ?: ArticleDetailState(),
                        onBackClick = { navController.popBackStack() },
                        onRetryClick = { viewModel.loadArticleDetail(article, force = true) }
                    )
                }

                // Après une restauration de processus, le cache se recharge : on patiente.
                uiState.isRefreshing -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                // Article introuvable une fois le chargement terminé : retour au fil
                // (effet de bord hors composition).
                else -> {
                    LaunchedEffect(articleId) {
                        navController.popBackStack()
                    }
                }
            }
        }
    }
}
