package fr.positiveactu.app.ui.feed

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import fr.positiveactu.app.R
import fr.positiveactu.app.data.model.NewsArticle
import fr.positiveactu.app.data.repository.UserLocation
import fr.positiveactu.app.domain.FeedFilter
import fr.positiveactu.app.domain.FilterOptions
import fr.positiveactu.app.domain.FlashSchedule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    articles: List<NewsArticle>,
    flashArticles: List<NewsArticle>,
    filter: FeedFilter,
    filterOptions: FilterOptions,
    favoriteIds: Set<String>,
    onFilterSelected: (FeedFilter) -> Unit,
    onToggleFavorite: (NewsArticle) -> Unit,
    userLocation: UserLocation,
    isInitialLoading: Boolean,
    isRefreshing: Boolean,
    lastRefreshFailed: Boolean,
    onArticleClick: (NewsArticle) -> Unit,
    isLocating: Boolean,
    messages: Flow<Int>,
    onLocationClick: () -> Unit,
    isFlashNotificationEnabled: Boolean,
    onFlashNotificationToggle: (Boolean) -> Unit,
    flashMinuteOfDay: Int,
    onFlashTimeSelected: (Int) -> Unit,
    onRefresh: () -> Unit,
    onAboutClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showFlashDialog by remember { mutableStateOf(false) }
    var showFlashTimePicker by remember { mutableStateOf(false) }
    // Le pager lit le nombre de pages et les clés depuis le même état : sinon, pendant le
    // chargement progressif, il peut demander la clé de la page 10 à l'ancienne liste de
    // 10 articles (IndexOutOfBoundsException).
    val currentArticles by rememberUpdatedState(articles)
    val pagerState = rememberPagerState(pageCount = { currentArticles.size })
    val coroutineScope = rememberCoroutineScope()

    // Tant que l'utilisateur n'a pas fait défiler le fil, le pager reste indexé par position :
    // la page 0 affiche toujours la une, même quand les flux suivants réordonnent la liste.
    // Dès le premier geste, il passe aux clés d'article pour que la carte lue ne bouge plus.
    var userHasScrolled by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(pagerState) {
        pagerState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) userHasScrolled = true
        }
    }
    // Changer de filtre affiche une autre liste : on repart de sa première carte.
    // Au retour du détail, le fil est recomposé de zéro et cet effet se relance : on compare
    // au filtre déjà appliqué (sauvegardé) pour ne pas ramener le lecteur à la une.
    var appliedFilterKey by rememberSaveable { mutableStateOf(filter.toString()) }
    LaunchedEffect(filter) {
        val filterKey = filter.toString()
        if (filterKey != appliedFilterKey) {
            appliedFilterKey = filterKey
            if (pagerState.currentPage != 0) pagerState.scrollToPage(0)
        }
    }
    val snackbarHostState = remember { SnackbarHostState() }

    // Échec de rafraîchissement alors qu'un fil (cache) est déjà affiché : simple message.
    val refreshFailedMessage = stringResource(R.string.refresh_failed_showing_cache)
    val retryLabel = stringResource(R.string.action_retry)
    LaunchedEffect(lastRefreshFailed) {
        if (lastRefreshFailed && articles.isNotEmpty()) {
            val result = snackbarHostState.showSnackbar(
                message = refreshFailedMessage,
                actionLabel = retryLabel,
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) onRefresh()
        }
    }
    val resources = LocalResources.current
    LaunchedEffect(messages) {
        messages.collect { message -> snackbarHostState.showSnackbar(resources.getString(message)) }
    }

    var showOverflowMenu by remember { mutableStateOf(false) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            modifier = Modifier.size(28.dp)
                        ) {
                            androidx.compose.foundation.Image(
                                painter = androidx.compose.ui.res.painterResource(id = fr.positiveactu.app.R.drawable.ic_app_logo),
                                contentDescription = stringResource(R.string.feed_logo_description),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontSize = 17.sp
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                },
                actions = {
                    // Flash 5 button
                    IconButton(
                        onClick = { showFlashDialog = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FlashOn,
                            contentDescription = stringResource(R.string.feed_flash_button),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Menu : actualiser, à propos et confidentialité
                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = stringResource(R.string.about_more_options),
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.about_refresh)) },
                                leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onRefresh()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.about_menu)) },
                                leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onAboutClick()
                                }
                            )
                        }
                    }

                    // Location Pill
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .clickable(onClickLabel = stringResource(R.string.feed_change_city)) { onLocationClick() }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            if (isLocating) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    strokeWidth = 1.5.dp,
                                    modifier = Modifier.size(12.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = if (userLocation.isGpsBased) Icons.Default.MyLocation else Icons.Default.LocationOn,
                                    contentDescription = stringResource(R.string.feed_location_icon),
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = if (isLocating) stringResource(R.string.feed_locating) else userLocation.cityName,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 140.dp)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (!isInitialLoading && (filterOptions.categories.isNotEmpty() || favoriteIds.isNotEmpty())) {
                FeedFilterBar(
                    selected = filter,
                    options = filterOptions,
                    favoritesCount = favoriteIds.size,
                    onSelect = onFilterSelected
                )
            }
            PullToRefreshBox(
                isRefreshing = isRefreshing && articles.isNotEmpty(),
                onRefresh = onRefresh,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (isInitialLoading) {
                    SkeletonNewsCard(
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (articles.isEmpty() && filter != FeedFilter.All) {
                    EmptyFilterMessage(
                        filter = filter,
                        onShowAll = { onFilterSelected(FeedFilter.All) },
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (articles.isEmpty()) {
                    EmptyFeedMessage(
                        isError = lastRefreshFailed,
                        onRetry = onRefresh,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    VerticalPager(
                        state = pagerState,
                        // Clé stable une fois le fil parcouru : quand la liste est enrichie puis
                        // retriée, la carte affichée reste la même. Avant, null = clé par position.
                        key = if (userHasScrolled) {
                            { page -> currentArticles.getOrNull(page)?.id ?: "page-$page" }
                        } else {
                            null
                        },
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        val article = currentArticles.getOrNull(page) ?: return@VerticalPager
                        NewsCardItem(
                            article = article,
                            pageIndex = page,
                            totalPages = articles.size,
                            isTopStory = page == 0 && filter == FeedFilter.All,
                            isFavorite = article.id in favoriteIds,
                            onToggleFavorite = { onToggleFavorite(article) },
                            onClick = { onArticleClick(article) },
                            onRefreshAtTop = { onRefresh() },
                            onFirstClick = {
                                coroutineScope.launch { pagerState.animateScrollToPage(0) }
                            },
                            onNextClick = {
                                if (page < articles.size - 1) {
                                    userHasScrolled = true
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(page + 1)
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    // Flash 5 Dialog : toujours tiré du fil complet, quel que soit le filtre.
    if (showFlashDialog) {
        val top5 = flashArticles
        AlertDialog(
            onDismissRequest = { showFlashDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.FlashOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.flash_dialog_title))
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .toggleable(
                                    value = isFlashNotificationEnabled,
                                    role = Role.Switch,
                                    onValueChange = onFlashNotificationToggle
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.flash_dialog_daily_switch),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Medium
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            // Le Row porte le clic (toggleable) : le Switch n'est qu'un indicateur.
                            Switch(checked = isFlashNotificationEnabled, onCheckedChange = null)
                        }
                    }
                    if (isFlashNotificationEnabled) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(role = Role.Button) { showFlashTimePicker = true }
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.flash_time_current, FlashSchedule.format(flashMinuteOfDay)),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = stringResource(R.string.flash_time_change),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.flash_dialog_intro),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    HorizontalDivider()
                    top5.forEachIndexed { index, article ->
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.clickable {
                                showFlashDialog = false
                                onArticleClick(article)
                            }
                        ) {
                            Text(
                                text = stringResource(R.string.flash_item, index + 1, article.title),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            )
                            Text(
                                text = article.summary,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (index < top5.size - 1) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFlashDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    if (showFlashTimePicker) {
        FlashTimePickerDialog(
            minuteOfDay = flashMinuteOfDay,
            onConfirm = { minuteOfDay ->
                showFlashTimePicker = false
                onFlashTimeSelected(minuteOfDay)
            },
            onDismiss = { showFlashTimePicker = false }
        )
    }
}

/** Choix de l'heure d'envoi du Flash 5, en minutes depuis minuit. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FlashTimePickerDialog(
    minuteOfDay: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = minuteOfDay / 60,
        initialMinute = minuteOfDay % 60,
        is24Hour = true
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.flash_time_title)) },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                TimePicker(state = state)
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) {
                Text(stringResource(R.string.action_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
fun NewsCardItem(
    article: NewsArticle,
    pageIndex: Int,
    totalPages: Int,
    isTopStory: Boolean,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit,
    onRefreshAtTop: () -> Unit,
    onFirstClick: () -> Unit,
    onNextClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .clickable { onClick() }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Zone Supérieure (40% - Image avec badges)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.38f)
            ) {
                AsyncImage(
                    model = article.imageUrl,
                    contentDescription = article.title,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize()
                )

                // Light gradient overlay for top badges
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.50f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // Top Badges
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Priority Badge
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Text(
                            text = if (isTopStory) stringResource(R.string.card_top_story) else article.category,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }

                    // Location Tag if available
                    article.locationName?.let { location ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.65f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = location,
                                    style = MaterialTheme.typography.labelSmall.copy(color = Color.White)
                                )
                            }
                        }
                    }
                }

                // Favori : sur l'image, donc fond sombre translucide et icône claire.
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.45f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                ) {
                    IconButton(onClick = onToggleFavorite, modifier = Modifier.size(44.dp)) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = stringResource(if (isFavorite) R.string.favorite_remove else R.string.favorite_add),
                            tint = if (isFavorite) Color(0xFFFCD34D) else Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Zone Centrale/Inférieure (62% - Contenu étendu remplissant le centre)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.62f)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Top
                ) {
                    // Top Reload Hint or Reading Time & Source Metadata Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = stringResource(R.string.card_source, article.source.name),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        // Masqué quand le flux ne fournit qu'un extrait : longueur réelle inconnue.
                        article.readingTimeMinutes?.let { minutes ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.card_reading_time, minutes),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                            }
                        }
                    }

                    if (pageIndex == 0) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .padding(bottom = 8.dp)
                                .clickable { onRefreshAtTop() }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.card_refresh_hint),
                                    style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSecondaryContainer)
                                )
                            }
                        }
                    }

                    // Article Title
                    Text(
                        text = article.title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 19.sp,
                            lineHeight = 24.sp
                        ),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Extended Article Body Text filling the center zone
                    Text(
                        text = article.summary,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 20.sp
                        ),
                        maxLines = 8,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Bottom Navigation Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { onClick() }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.card_read_more),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    // Retour direct à la première carte, depuis n'importe quelle autre.
                    if (pageIndex > 0) {
                        IconButton(onClick = onFirstClick) {
                            Icon(
                                imageVector = Icons.Default.VerticalAlignTop,
                                contentDescription = stringResource(R.string.card_first_description),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    if (pageIndex < totalPages - 1) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.clickable { onNextClick() }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.card_next),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = stringResource(R.string.card_next_description),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Fil vide après chargement : erreur réseau (aucun flux joignable, pas de cache)
 * ou, cas rare, aucune actualité renvoyée par les sources.
 * Défilable pour que le pull-to-refresh fonctionne aussi sur cet écran.
 */
@Composable
private fun EmptyFeedMessage(
    isError: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = if (isError) Icons.Default.CloudOff else Icons.Default.Inbox,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(if (isError) R.string.feed_error_title else R.string.feed_empty_title),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(if (isError) R.string.feed_error_message else R.string.feed_empty_message),
            style = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(onClick = onRetry) {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.action_retry))
        }
    }
}

/** Barre de filtres défilable : Tout, Favoris, catégories puis sources. */
@Composable
private fun FeedFilterBar(
    selected: FeedFilter,
    options: FilterOptions,
    favoritesCount: Int,
    onSelect: (FeedFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item(key = "all") {
            FilterChip(
                selected = selected == FeedFilter.All,
                onClick = { onSelect(FeedFilter.All) },
                label = { Text(stringResource(R.string.filter_all)) }
            )
        }
        item(key = "favorites") {
            FilterChip(
                selected = selected == FeedFilter.Favorites,
                onClick = { onSelect(FeedFilter.Favorites) },
                label = { Text(
                        if (favoritesCount > 0) {
                            stringResource(R.string.filter_favorites_count, favoritesCount)
                        } else {
                            stringResource(R.string.filter_favorites)
                        }
                    ) },
                leadingIcon = {
                    Icon(
                        imageVector = if (selected == FeedFilter.Favorites) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = null,
                        modifier = Modifier.size(FilterChipDefaults.IconSize)
                    )
                }
            )
        }
        items(options.categories, key = { "category-$it" }) { category ->
            val chipFilter = FeedFilter.Category(category)
            FilterChip(
                selected = selected == chipFilter,
                onClick = { onSelect(if (selected == chipFilter) FeedFilter.All else chipFilter) },
                label = { Text(category) }
            )
        }
        if (options.sources.size > 1) {
            item(key = "divider") {
                VerticalDivider(modifier = Modifier.height(24.dp))
            }
            items(options.sources, key = { "source-${it.id}" }) { source ->
                val chipFilter = FeedFilter.Source(source.id)
                FilterChip(
                    selected = selected == chipFilter,
                    onClick = { onSelect(if (selected == chipFilter) FeedFilter.All else chipFilter) },
                    label = { Text(source.name) }
                )
            }
        }
    }
}

/** Filtre actif sans aucun article (typiquement : aucun favori enregistré). */
@Composable
private fun EmptyFilterMessage(
    filter: FeedFilter,
    onShowAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isFavorites = filter == FeedFilter.Favorites
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = if (isFavorites) Icons.Default.FavoriteBorder else Icons.Default.Inbox,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(if (isFavorites) R.string.favorites_empty_title else R.string.filter_empty_title),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(if (isFavorites) R.string.favorites_empty_message else R.string.filter_empty_message),
            style = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(onClick = onShowAll) {
            Text(stringResource(R.string.filter_show_all))
        }
    }
}

/**
 * Carte factice affichée pendant le tout premier chargement, le temps que le
 * premier flux arrive. Évite un écran vide ou un simple spinner.
 */
@Composable
private fun SkeletonNewsCard(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeletonPulse"
    )
    val blockColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f * pulse)

    Card(
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        modifier = modifier.padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.38f)
                    .background(blockColor)
            )

            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .height(24.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(blockColor)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.6f)
                        .height(24.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(blockColor)
                )
                Spacer(modifier = Modifier.height(6.dp))
                repeat(5) { index ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (index == 4) 0.55f else 1f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(blockColor)
                    )
                }
            }
        }
    }
}
