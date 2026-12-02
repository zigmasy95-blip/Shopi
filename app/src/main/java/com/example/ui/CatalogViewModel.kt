package com.example.ui

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.CachedFilterSnapshot
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.PriceTier
import com.example.data.model.Product
import com.example.data.model.ProductCategory
import com.example.data.model.SortOption
import com.example.data.model.StoreSource
import com.example.data.repository.ProductRepository
import com.example.domain.SearchNormalizer
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class AppTab {
    EXPLORE,
    TOP_STORES,
    FAVORITES,
}

enum class StoreRankingMode(val label: String) {
    MOST_SAVING("الأكثر توفيراً"),
    MOST_USED("الأكثر استخداماً"),
}

@Immutable
data class StoreInsight(
    val store: StoreSource,
    val productCount: Int,
    val avgSavingsPercent: Int,
    val lowestPrice: Double,
    val avgRating: Double,
    val totalSales: Int,
    val userVisits: Int,
)

@Immutable
sealed interface WebViewerSession {
    @Immutable
    data class ProductSession(
        val product: Product,
        val relatedProducts: List<Product>,
    ) : WebViewerSession

    @Immutable
    data class DirectUrlSession(
        val title: String,
        val store: StoreSource,
        val url: String,
    ) : WebViewerSession
}

@Immutable
data class CatalogUiState(
    val isInitialLoading: Boolean = true,
    val allProducts: List<Product> = emptyList(),
    val filteredProducts: List<Product> = emptyList(),
    val displayedProducts: List<Product> = emptyList(),
    val searchQuery: String = "",
    val debouncedQuery: String = "",
    val isSearchDebouncing: Boolean = false,
    val isSearchFocused: Boolean = false,
    val selectedStore: StoreSource? = null,
    val selectedCategory: ProductCategory? = null,
    val selectedPriceTier: PriceTier = PriceTier.ALL,
    val minPriceInput: String = "",
    val maxPriceInput: String = "",
    val minRating: Double = 0.0,
    val sortOption: SortOption = SortOption.RELEVANCE,
    val favoriteIds: Set<String> = emptySet(),
    val searchHistory: List<String> = emptyList(),
    val popularSearches: List<String> = DEFAULT_POPULAR_SEARCHES,
    val activeTab: AppTab = AppTab.EXPLORE,
    val storeRankingMode: StoreRankingMode = StoreRankingMode.MOST_SAVING,
    val storeInsights: List<StoreInsight> = emptyList(),
    val storeVisitCounts: Map<String, Int> = emptyMap(),
    val visibleCount: Int = PAGE_SIZE,
    val webSession: WebViewerSession? = null,
    val isFilterSheetOpen: Boolean = false,
    val isFeedDialogOpen: Boolean = false,
    val isSyncingFeed: Boolean = false,
    val feedStatusMessage: String? = null,
) {
    val totalCatalogCount: Int get() = allProducts.size
    val totalMatchingCount: Int get() = filteredProducts.size
    val remainingCount: Int get() = (filteredProducts.size - displayedProducts.size).coerceAtLeast(0)
    val hasMoreItems: Boolean get() = remainingCount > 0
    val activeFilterCount: Int
        get() {
            var count = 0
            if (selectedStore != null) count++
            if (selectedCategory != null) count++
            if (selectedPriceTier != PriceTier.ALL || minPriceInput.isNotBlank() || maxPriceInput.isNotBlank()) count++
            if (minRating > 0.0) count++
            if (sortOption != SortOption.RELEVANCE) count++
            return count
        }
    val hasAnyFilterOrQuery: Boolean
        get() = searchQuery.isNotBlank() || activeFilterCount > 0
}

private const val PAGE_SIZE = 18
private const val SEARCH_DEBOUNCE_MS = 250L

private val DEFAULT_POPULAR_SEARCHES = listOf(
    "سماعات",
    "ساعة ذكية",
    "Temu",
    "Google Shopping",
    "إضاءة LED",
    "حقيبة",
    "مطبخ",
    "أدوات",
)

@OptIn(FlowPreview::class)
class CatalogViewModel(application: Application) : AndroidViewModel(application) {

    private val productRepository = ProductRepository(application.applicationContext)
    private val prefsRepository = UserPreferencesRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(CatalogUiState())
    val uiState: StateFlow<CatalogUiState> = _uiState.asStateFlow()

    private val queryInputFlow = MutableStateFlow("")
    private var hasRestoredFilters = false

    init {
        loadInitialData()
        observeSearchDebounce()
        observeUserPreferences()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            val products = productRepository.loadEmbeddedProducts()
            val savedFilters = prefsRepository.cachedFilters.first()
            hasRestoredFilters = true
            queryInputFlow.value = savedFilters.searchQuery

            _uiState.update { state ->
                val updated = state.copy(
                    isInitialLoading = false,
                    allProducts = products,
                    searchQuery = savedFilters.searchQuery,
                    debouncedQuery = savedFilters.searchQuery,
                    selectedStore = savedFilters.selectedStore,
                    selectedCategory = savedFilters.selectedCategory,
                    selectedPriceTier = savedFilters.priceTier,
                    minPriceInput = savedFilters.minPriceInput,
                    maxPriceInput = savedFilters.maxPriceInput,
                    minRating = savedFilters.minRating,
                    sortOption = savedFilters.sortOption,
                )
                recomputeStoreInsights(recomputeFiltered(updated, resetPagination = true))
            }
        }
    }

    private fun observeSearchDebounce() {
        viewModelScope.launch {
            queryInputFlow
                .debounce(SEARCH_DEBOUNCE_MS)
                .distinctUntilChanged()
                .collectLatest { debounced ->
                    if (!hasRestoredFilters) return@collectLatest
                    _uiState.update { state ->
                        val updated = state.copy(
                            debouncedQuery = debounced,
                            isSearchDebouncing = false,
                        )
                        recomputeFiltered(updated, resetPagination = true)
                    }
                    persistCurrentFilters()
                }
        }
    }

    private fun observeUserPreferences() {
        viewModelScope.launch {
            prefsRepository.favoriteIds.collectLatest { favs ->
                _uiState.update { state ->
                    val updated = state.copy(favoriteIds = favs)
                    if (state.activeTab == AppTab.FAVORITES) {
                        recomputeFiltered(updated, resetPagination = false)
                    } else {
                        updated
                    }
                }
            }
        }
        viewModelScope.launch {
            prefsRepository.searchHistory.collectLatest { history ->
                _uiState.update { it.copy(searchHistory = history) }
            }
        }
        viewModelScope.launch {
            prefsRepository.storeVisitCounts.collectLatest { visits ->
                _uiState.update { state ->
                    recomputeStoreInsights(state.copy(storeVisitCounts = visits))
                }
            }
        }
    }

    fun onSearchQueryChange(newQuery: String) {
        _uiState.update {
            it.copy(
                searchQuery = newQuery,
                isSearchDebouncing = newQuery != it.debouncedQuery,
            )
        }
        queryInputFlow.value = newQuery
    }

    fun onSearchSubmit(queryOverride: String? = null) {
        val target = (queryOverride ?: _uiState.value.searchQuery).trim()
        if (target.isNotEmpty()) {
            viewModelScope.launch {
                prefsRepository.addSearchHistory(target)
            }
        }
        queryInputFlow.value = target
        _uiState.update { state ->
            val updated = state.copy(
                searchQuery = target,
                debouncedQuery = target,
                isSearchDebouncing = false,
                isSearchFocused = false,
            )
            recomputeFiltered(updated, resetPagination = true)
        }
        persistCurrentFilters()
    }

    fun onSearchInGoogleShopping(queryOverride: String? = null) {
        val raw = (queryOverride ?: _uiState.value.searchQuery).trim()
        val effectiveQuery = raw.ifBlank { "عروض وتخفيضات تسوق" }
        if (raw.length >= 2) {
            viewModelScope.launch { prefsRepository.addSearchHistory(raw) }
        }
        recordStoreVisit(StoreSource.GOOGLE_SHOPPING)
        _uiState.update {
            it.copy(
                isSearchFocused = false,
                webSession = WebViewerSession.DirectUrlSession(
                    title = "Google Shopping: $effectiveQuery",
                    store = StoreSource.GOOGLE_SHOPPING,
                    url = StoreSource.GOOGLE_SHOPPING.buildSearchUrl(effectiveQuery),
                ),
            )
        }
    }

    fun onSearchFocusChange(focused: Boolean) {
        _uiState.update { it.copy(isSearchFocused = focused) }
    }

    fun onRemoveHistoryItem(item: String) {
        viewModelScope.launch { prefsRepository.removeSearchHistoryItem(item) }
    }

    fun onClearSearchHistory() {
        viewModelScope.launch { prefsRepository.clearSearchHistory() }
    }

    fun onStoreSelected(store: StoreSource?) {
        _uiState.update { state ->
            val next = if (state.selectedStore == store) null else store
            val updated = state.copy(selectedStore = next)
            recomputeFiltered(updated, resetPagination = true)
        }
        persistCurrentFilters()
    }

    fun onFilterByStoreAndExplore(store: StoreSource) {
        _uiState.update { state ->
            val updated = state.copy(
                activeTab = AppTab.EXPLORE,
                selectedStore = store,
            )
            recomputeFiltered(updated, resetPagination = true)
        }
        persistCurrentFilters()
    }

    fun onCategorySelected(category: ProductCategory?) {
        _uiState.update { state ->
            val next = if (state.selectedCategory == category) null else category
            val updated = state.copy(selectedCategory = next)
            recomputeFiltered(updated, resetPagination = true)
        }
        persistCurrentFilters()
    }

    fun onPriceTierSelected(tier: PriceTier) {
        _uiState.update { state ->
            val updated = state.copy(
                selectedPriceTier = tier,
                minPriceInput = tier.minPrice?.toInt()?.toString().orEmpty(),
                maxPriceInput = tier.maxPrice?.toInt()?.toString().orEmpty(),
            )
            recomputeFiltered(updated, resetPagination = true)
        }
        persistCurrentFilters()
    }

    fun onCustomPriceChanged(minInput: String, maxInput: String) {
        val sanitizedMin = minInput.filter { it.isDigit() || it == '.' }
        val sanitizedMax = maxInput.filter { it.isDigit() || it == '.' }
        _uiState.update { state ->
            val updated = state.copy(
                selectedPriceTier = PriceTier.ALL,
                minPriceInput = sanitizedMin,
                maxPriceInput = sanitizedMax,
            )
            recomputeFiltered(updated, resetPagination = true)
        }
        persistCurrentFilters()
    }

    fun onMinRatingSelected(rating: Double) {
        _uiState.update { state ->
            val updated = state.copy(minRating = rating)
            recomputeFiltered(updated, resetPagination = true)
        }
        persistCurrentFilters()
    }

    fun onSortOptionSelected(option: SortOption) {
        _uiState.update { state ->
            val updated = state.copy(sortOption = option)
            recomputeFiltered(updated, resetPagination = true)
        }
        persistCurrentFilters()
    }

    fun onResetFilters() {
        queryInputFlow.value = ""
        _uiState.update { state ->
            val updated = state.copy(
                searchQuery = "",
                debouncedQuery = "",
                isSearchDebouncing = false,
                selectedStore = null,
                selectedCategory = null,
                selectedPriceTier = PriceTier.ALL,
                minPriceInput = "",
                maxPriceInput = "",
                minRating = 0.0,
                sortOption = SortOption.RELEVANCE,
            )
            recomputeFiltered(updated, resetPagination = true)
        }
        persistCurrentFilters()
    }

    fun onTabSelected(tab: AppTab) {
        _uiState.update { state ->
            val updated = state.copy(activeTab = tab)
            if (tab == AppTab.TOP_STORES) {
                recomputeStoreInsights(updated)
            } else {
                recomputeFiltered(updated, resetPagination = true)
            }
        }
    }

    fun onStoreRankingModeChanged(mode: StoreRankingMode) {
        _uiState.update { state ->
            recomputeStoreInsights(state.copy(storeRankingMode = mode))
        }
    }

    fun onLoadMore() {
        _uiState.update { state ->
            val nextLimit = (state.visibleCount + PAGE_SIZE).coerceAtMost(state.filteredProducts.size)
            state.copy(
                visibleCount = nextLimit,
                displayedProducts = state.filteredProducts.take(nextLimit),
            )
        }
    }

    fun onToggleFavorite(productId: String) {
        viewModelScope.launch {
            prefsRepository.toggleFavorite(productId)
        }
    }

    fun onOpenProductInStore(product: Product) {
        recordStoreVisit(product.sourceStore)
        _uiState.update { state ->
            val sameCategoryOtherStores = state.allProducts.filter {
                it.id != product.id && it.category == product.category && it.sourceStore != product.sourceStore
            }
            val sameCategoryAny = state.allProducts.filter {
                it.id != product.id && it.category == product.category
            }
            val related = (sameCategoryOtherStores + sameCategoryAny)
                .distinctBy { it.id }
                .take(12)

            state.copy(
                webSession = WebViewerSession.ProductSession(
                    product = product,
                    relatedProducts = related,
                )
            )
        }
    }

    fun onOpenStoreHomepage(store: StoreSource) {
        recordStoreVisit(store)
        _uiState.update {
            it.copy(
                webSession = WebViewerSession.DirectUrlSession(
                    title = store.displayName,
                    store = store,
                    url = store.homepageUrl,
                )
            )
        }
    }

    fun onCompareProductOnGoogle(product: Product) {
        recordStoreVisit(StoreSource.GOOGLE_SHOPPING)
        _uiState.update {
            it.copy(
                webSession = WebViewerSession.DirectUrlSession(
                    title = "مقارنة جوجل: ${product.name}",
                    store = StoreSource.GOOGLE_SHOPPING,
                    url = StoreSource.GOOGLE_SHOPPING.buildSearchUrl(product.name),
                )
            )
        }
    }

    fun onDismissWebViewer() {
        _uiState.update { it.copy(webSession = null) }
    }

    fun recordStoreVisit(store: StoreSource) {
        viewModelScope.launch {
            prefsRepository.recordStoreVisit(store)
        }
    }

    fun onSetFilterSheetOpen(open: Boolean) {
        _uiState.update { it.copy(isFilterSheetOpen = open) }
    }

    fun onSetFeedDialogOpen(open: Boolean) {
        _uiState.update { it.copy(isFeedDialogOpen = open, feedStatusMessage = null) }
    }

    fun onImportOpenJsonFeed(url: String) {
        if (url.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingFeed = true, feedStatusMessage = null) }
            val result = productRepository.fetchAndMergeOpenFeed(url)
            result.fold(
                onSuccess = { merged ->
                    _uiState.update { state ->
                        val updated = state.copy(
                            isSyncingFeed = false,
                            allProducts = merged,
                            isFeedDialogOpen = false,
                            feedStatusMessage = "تم تحديث الكتالوج (${merged.size} منتج فريد)",
                        )
                        recomputeStoreInsights(recomputeFiltered(updated, resetPagination = true))
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSyncingFeed = false,
                            feedStatusMessage = "تعذر الجلب: ${err.localizedMessage ?: "رابط غير صالح"}",
                        )
                    }
                },
            )
        }
    }

    fun onDismissStatusMessage() {
        _uiState.update { it.copy(feedStatusMessage = null) }
    }

    private fun recomputeStoreInsights(state: CatalogUiState): CatalogUiState {
        val trackedStores = listOf(
            StoreSource.TEMU,
            StoreSource.ALIEXPRESS,
            StoreSource.ALIBABA,
            StoreSource.AMAZON,
            StoreSource.SHEIN,
            StoreSource.GOOGLE_SHOPPING,
        )

        val insights = trackedStores.map { store ->
            val storeProducts = state.allProducts.filter { it.sourceStore == store }
            val discounts = storeProducts.mapNotNull { prod ->
                val orig = prod.originalPrice
                if (orig != null && orig > prod.price) {
                    (((orig - prod.price) / orig) * 100.0).roundToInt()
                } else {
                    null
                }
            }
            val avgSavings = if (discounts.isNotEmpty()) discounts.average().roundToInt() else 30
            val lowest = storeProducts.minOfOrNull { it.price } ?: 4.99
            val avgRating = if (storeProducts.isNotEmpty()) {
                (storeProducts.map { it.rating }.average() * 10.0).roundToInt() / 10.0
            } else {
                4.8
            }
            val totalSales = storeProducts.sumOf { it.salesCount }
            val visits = state.storeVisitCounts[store.name] ?: 0

            StoreInsight(
                store = store,
                productCount = storeProducts.size,
                avgSavingsPercent = avgSavings,
                lowestPrice = lowest,
                avgRating = avgRating,
                totalSales = totalSales,
                userVisits = visits,
            )
        }

        val sortedInsights = when (state.storeRankingMode) {
            StoreRankingMode.MOST_SAVING -> insights.sortedWith(
                compareByDescending<StoreInsight> { it.avgSavingsPercent }
                    .thenBy { it.lowestPrice }
            )
            StoreRankingMode.MOST_USED -> insights.sortedWith(
                compareByDescending<StoreInsight> { it.userVisits * 10000 + it.totalSales }
                    .thenByDescending { it.productCount }
            )
        }

        return state.copy(storeInsights = sortedInsights)
    }

    private fun recomputeFiltered(state: CatalogUiState, resetPagination: Boolean): CatalogUiState {
        val basePool = if (state.activeTab == AppTab.FAVORITES) {
            state.allProducts.filter { it.id in state.favoriteIds }
        } else {
            state.allProducts
        }

        val minP = state.minPriceInput.toDoubleOrNull() ?: state.selectedPriceTier.minPrice
        val maxP = state.maxPriceInput.toDoubleOrNull() ?: state.selectedPriceTier.maxPrice
        val query = state.debouncedQuery.trim()

        val scored = basePool.mapNotNull { product ->
            if (state.selectedStore != null && product.sourceStore != state.selectedStore) {
                return@mapNotNull null
            }
            if (state.selectedCategory != null && product.category != state.selectedCategory) {
                return@mapNotNull null
            }
            if (minP != null && product.price < minP) {
                return@mapNotNull null
            }
            if (maxP != null && product.price > maxP) {
                return@mapNotNull null
            }
            if (state.minRating > 0.0 && product.rating < state.minRating) {
                return@mapNotNull null
            }
            val score = SearchNormalizer.relevanceScore(product, query)
            if (score <= 0) return@mapNotNull null
            product to score
        }

        val sorted = when (state.sortOption) {
            SortOption.RELEVANCE -> scored.sortedWith(
                compareByDescending<Pair<Product, Int>> { it.second }
                    .thenByDescending { it.first.salesCount }
            ).map { it.first }

            SortOption.PRICE_LOW_HIGH -> scored.map { it.first }.sortedBy { it.price }
            SortOption.PRICE_HIGH_LOW -> scored.map { it.first }.sortedByDescending { it.price }
            SortOption.HIGHEST_RATED -> scored.map { it.first }.sortedWith(
                compareByDescending<Product> { it.rating }.thenByDescending { it.salesCount }
            )
        }

        val nextVisible = if (resetPagination) {
            PAGE_SIZE.coerceAtMost(sorted.size.coerceAtLeast(PAGE_SIZE))
        } else {
            state.visibleCount.coerceAtLeast(PAGE_SIZE)
        }

        return state.copy(
            filteredProducts = sorted,
            visibleCount = nextVisible,
            displayedProducts = sorted.take(nextVisible),
        )
    }

    private fun persistCurrentFilters() {
        val s = _uiState.value
        viewModelScope.launch {
            prefsRepository.saveFilterSnapshot(
                CachedFilterSnapshot(
                    searchQuery = s.searchQuery,
                    selectedStore = s.selectedStore,
                    selectedCategory = s.selectedCategory,
                    priceTier = s.selectedPriceTier,
                    minPriceInput = s.minPriceInput,
                    maxPriceInput = s.maxPriceInput,
                    minRating = s.minRating,
                    sortOption = s.sortOption,
                )
            )
        }
    }
}
