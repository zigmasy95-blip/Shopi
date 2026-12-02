package com.example.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ads.UnityAdManager
import com.example.ads.findActivity
import com.example.data.model.Product
import com.example.data.model.StoreSource
import com.example.domain.UrlLauncher
import com.example.ui.components.AdvancedFilterBottomSheet
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FeedImportDialog
import com.example.ui.components.FilterControls
import com.example.ui.components.HeroHeader
import com.example.ui.components.PaginationFooter
import com.example.ui.components.ProductCard
import com.example.ui.components.ProductStoreViewer
import com.example.ui.components.SearchSection
import com.example.ui.components.TopStoresView
import com.example.ui.components.UnityBannerAd

@Composable
fun SouqPlusScreen(
    viewModel: CatalogViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val snackbarHostState = remember { SnackbarHostState() }
    val gridState = rememberLazyGridState()

    LaunchedEffect(Unit) {
        UnityAdManager.initialize(context)
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val totalItems = gridState.layoutInfo.totalItemsCount
            val lastVisibleIndex = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            totalItems > 6 && lastVisibleIndex >= totalItems - 5
        }
    }

    LaunchedEffect(shouldLoadMore, state.hasMoreItems, state.activeTab) {
        if (state.activeTab != AppTab.TOP_STORES &&
            shouldLoadMore &&
            state.hasMoreItems &&
            !state.isInitialLoading
        ) {
            viewModel.onLoadMore()
        }
    }

    BackHandler(enabled = state.activeTab != AppTab.EXPLORE) {
        viewModel.onTabSelected(AppTab.EXPLORE)
    }

    LaunchedEffect(state.feedStatusMessage) {
        val msg = state.feedStatusMessage
        if (!msg.isNullOrBlank() && !state.isFeedDialogOpen) {
            snackbarHostState.showSnackbar(msg)
            viewModel.onDismissStatusMessage()
        }
    }

    val openExternalUrl: (String, Map<String, String>) -> Unit = remember(context) {
        { url, params ->
            val opened = UrlLauncher.openExternalUrl(context, url, params)
            if (!opened) {
                Toast.makeText(
                    context,
                    context.getString(R.string.open_external_error),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    val openProductExternal: (Product) -> Unit = remember(context) {
        { product ->
            viewModel.recordStoreVisit(product.sourceStore)
            openExternalUrl(product.productUrl, product.trackingParams)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                Column {
                    UnityBannerAd(
                        modifier = if (useNavigationRail) {
                            Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                        } else {
                            Modifier
                        },
                    )
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars,
                        ) {
                            NavigationBarItem(
                                selected = state.activeTab == AppTab.EXPLORE,
                                onClick = { viewModel.onTabSelected(AppTab.EXPLORE) },
                                icon = {
                                    Icon(
                                        imageVector = if (state.activeTab == AppTab.EXPLORE) {
                                            Icons.Rounded.Storefront
                                        } else {
                                            Icons.Outlined.Storefront
                                        },
                                        contentDescription = stringResource(R.string.explore_tab),
                                    )
                                },
                                label = { Text(stringResource(R.string.explore_tab), maxLines = 1) },
                                modifier = Modifier.testTag("nav_explore"),
                            )
                            NavigationBarItem(
                                selected = state.activeTab == AppTab.TOP_STORES,
                                onClick = { viewModel.onTabSelected(AppTab.TOP_STORES) },
                                icon = {
                                    Icon(
                                        imageVector = if (state.activeTab == AppTab.TOP_STORES) {
                                            Icons.Rounded.WorkspacePremium
                                        } else {
                                            Icons.Outlined.WorkspacePremium
                                        },
                                        contentDescription = stringResource(R.string.top_stores_tab),
                                    )
                                },
                                label = { Text(stringResource(R.string.top_stores_tab), maxLines = 1) },
                                modifier = Modifier.testTag("nav_top_stores"),
                            )
                            NavigationBarItem(
                                selected = state.activeTab == AppTab.FAVORITES,
                                onClick = { viewModel.onTabSelected(AppTab.FAVORITES) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (state.favoriteIds.isNotEmpty()) {
                                                Badge { Text(state.favoriteIds.size.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (state.activeTab == AppTab.FAVORITES) {
                                                Icons.Rounded.Favorite
                                            } else {
                                                Icons.Outlined.FavoriteBorder
                                            },
                                            contentDescription = stringResource(R.string.favorites_tab),
                                        )
                                    }
                                },
                                label = { Text(stringResource(R.string.favorites_tab), maxLines = 1) },
                                modifier = Modifier.testTag("nav_favorites"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.statusBars),
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        NavigationRailItem(
                            selected = state.activeTab == AppTab.EXPLORE,
                            onClick = { viewModel.onTabSelected(AppTab.EXPLORE) },
                            icon = {
                                Icon(
                                    imageVector = if (state.activeTab == AppTab.EXPLORE) {
                                        Icons.Rounded.Storefront
                                    } else {
                                        Icons.Outlined.Storefront
                                    },
                                    contentDescription = stringResource(R.string.explore_tab),
                                )
                            },
                            label = { Text(stringResource(R.string.explore_tab)) },
                            modifier = Modifier.testTag("rail_explore"),
                        )
                        NavigationRailItem(
                            selected = state.activeTab == AppTab.TOP_STORES,
                            onClick = { viewModel.onTabSelected(AppTab.TOP_STORES) },
                            icon = {
                                Icon(
                                    imageVector = if (state.activeTab == AppTab.TOP_STORES) {
                                        Icons.Rounded.WorkspacePremium
                                    } else {
                                        Icons.Outlined.WorkspacePremium
                                    },
                                    contentDescription = stringResource(R.string.top_stores_tab),
                                )
                            },
                            label = { Text(stringResource(R.string.top_stores_tab)) },
                            modifier = Modifier.testTag("rail_top_stores"),
                        )
                        NavigationRailItem(
                            selected = state.activeTab == AppTab.FAVORITES,
                            onClick = { viewModel.onTabSelected(AppTab.FAVORITES) },
                            icon = {
                                BadgedBox(
                                    badge = {
                                        if (state.favoriteIds.isNotEmpty()) {
                                            Badge { Text(state.favoriteIds.size.toString()) }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (state.activeTab == AppTab.FAVORITES) {
                                            Icons.Rounded.Favorite
                                        } else {
                                            Icons.Outlined.FavoriteBorder
                                        },
                                        contentDescription = stringResource(R.string.favorites_tab),
                                    )
                                }
                            },
                            label = { Text(stringResource(R.string.favorites_tab)) },
                            modifier = Modifier.testTag("rail_favorites"),
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    if (state.isInitialLoading) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            CircularProgressIndicator()
                        }
                    } else if (state.activeTab == AppTab.TOP_STORES) {
                        TopStoresView(
                            insights = state.storeInsights,
                            rankingMode = state.storeRankingMode,
                            onRankingModeChanged = viewModel::onStoreRankingModeChanged,
                            onBrowseStoreProducts = viewModel::onFilterByStoreAndExplore,
                            onVisitStoreWebsite = viewModel::onOpenStoreHomepage,
                            onOpenGoogleShopping = { viewModel.onOpenStoreHomepage(StoreSource.GOOGLE_SHOPPING) },
                        )
                    } else {
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Adaptive(minSize = 160.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 1120.dp),
                            contentPadding = PaddingValues(
                                start = 14.dp,
                                end = 14.dp,
                                top = 12.dp,
                                bottom = 24.dp,
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "hero_header") {
                                HeroHeader(
                                    totalProducts = state.totalCatalogCount,
                                    favoritesCount = state.favoriteIds.size,
                                    onOpenFeedImport = { viewModel.onSetFeedDialogOpen(true) },
                                )
                            }

                            item(span = { GridItemSpan(maxLineSpan) }, key = "search_section") {
                                SearchSection(
                                    query = state.searchQuery,
                                    isDebouncing = state.isSearchDebouncing,
                                    isFocused = state.isSearchFocused,
                                    searchHistory = state.searchHistory,
                                    popularSearches = state.popularSearches,
                                    onQueryChange = viewModel::onSearchQueryChange,
                                    onSubmit = viewModel::onSearchSubmit,
                                    onSearchInGoogle = viewModel::onSearchInGoogleShopping,
                                    onFocusChange = viewModel::onSearchFocusChange,
                                    onRemoveHistoryItem = viewModel::onRemoveHistoryItem,
                                    onClearHistory = viewModel::onClearSearchHistory,
                                )
                            }

                            item(span = { GridItemSpan(maxLineSpan) }, key = "filter_controls") {
                                FilterControls(
                                    selectedStore = state.selectedStore,
                                    selectedCategory = state.selectedCategory,
                                    sortOption = state.sortOption,
                                    totalMatchingCount = state.totalMatchingCount,
                                    displayedCount = state.displayedProducts.size,
                                    activeFilterCount = state.activeFilterCount,
                                    hasAnyFilterOrQuery = state.hasAnyFilterOrQuery,
                                    onStoreSelected = viewModel::onStoreSelected,
                                    onCategorySelected = viewModel::onCategorySelected,
                                    onSortSelected = viewModel::onSortOptionSelected,
                                    onOpenAdvancedFilters = { viewModel.onSetFilterSheetOpen(true) },
                                    onResetFilters = viewModel::onResetFilters,
                                )
                            }

                            if (state.displayedProducts.isEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "empty_state") {
                                    EmptyStateView(
                                        isFavoritesTab = state.activeTab == AppTab.FAVORITES,
                                        onActionClick = {
                                            if (state.activeTab == AppTab.FAVORITES) {
                                                viewModel.onTabSelected(AppTab.EXPLORE)
                                            } else {
                                                viewModel.onResetFilters()
                                            }
                                        },
                                    )
                                }
                            } else {
                                items(
                                    items = state.displayedProducts,
                                    key = { it.id },
                                ) { product ->
                                    ProductCard(
                                        product = product,
                                        isFavorite = product.id in state.favoriteIds,
                                        onCardClick = {
                                            viewModel.onOpenProductInStore(product)
                                            UnityAdManager.maybeShowInterstitial(activity)
                                        },
                                        onGoToStoreClick = { openProductExternal(product) },
                                        onToggleFavorite = { viewModel.onToggleFavorite(product.id) },
                                    )
                                }

                                if (state.hasMoreItems) {
                                    item(span = { GridItemSpan(maxLineSpan) }, key = "pagination_footer") {
                                        PaginationFooter(
                                            remainingCount = state.remainingCount,
                                            onLoadMore = viewModel::onLoadMore,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.isFilterSheetOpen) {
        AdvancedFilterBottomSheet(
            selectedPriceTier = state.selectedPriceTier,
            minPriceInput = state.minPriceInput,
            maxPriceInput = state.maxPriceInput,
            minRating = state.minRating,
            sortOption = state.sortOption,
            onPriceTierSelected = viewModel::onPriceTierSelected,
            onCustomPriceChanged = viewModel::onCustomPriceChanged,
            onMinRatingSelected = viewModel::onMinRatingSelected,
            onSortOptionSelected = viewModel::onSortOptionSelected,
            onResetFilters = viewModel::onResetFilters,
            onDismiss = { viewModel.onSetFilterSheetOpen(false) },
        )
    }

    AnimatedVisibility(
        visible = state.webSession != null,
        enter = fadeIn() + slideInVertically(initialOffsetY = { it / 5 }),
        exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 5 }),
    ) {
        state.webSession?.let { session ->
            ProductStoreViewer(
                session = session,
                favoriteIds = state.favoriteIds,
                onToggleFavorite = viewModel::onToggleFavorite,
                onSelectProduct = viewModel::onOpenProductInStore,
                onCompareInGoogle = viewModel::onCompareProductOnGoogle,
                onOpenExternalUrl = openExternalUrl,
                onDismiss = viewModel::onDismissWebViewer,
            )
        }
    }

    if (state.isFeedDialogOpen) {
        FeedImportDialog(
            isSyncing = state.isSyncingFeed,
            statusMessage = state.feedStatusMessage,
            onImport = viewModel::onImportOpenJsonFeed,
            onDismiss = { viewModel.onSetFeedDialogOpen(false) },
        )
    }
}
