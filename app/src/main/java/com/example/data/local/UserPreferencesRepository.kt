package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.PriceTier
import com.example.data.model.ProductCategory
import com.example.data.model.SortOption
import com.example.data.model.StoreSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.souqDataStore: DataStore<Preferences> by preferencesDataStore(name = "souqplus_local_prefs")

data class CachedFilterSnapshot(
    val searchQuery: String = "",
    val selectedStore: StoreSource? = null,
    val selectedCategory: ProductCategory? = null,
    val priceTier: PriceTier = PriceTier.ALL,
    val minPriceInput: String = "",
    val maxPriceInput: String = "",
    val minRating: Double = 0.0,
    val sortOption: SortOption = SortOption.RELEVANCE,
)

/**
 * التخزين المحلي على الجهاز (Local Storage عبر DataStore):
 * - حفظ قائمة المفضلة
 * - حفظ سجل البحث الأخير
 * - تخزين مؤقت لحالة البحث والفلاتر بين الجلسات
 * - تتبع عدد زيارات كل متجر لحساب المواقع الأكثر استخداماً محلياً
 */
class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val FAVORITE_IDS = stringSetPreferencesKey("favorite_product_ids")
        val SEARCH_HISTORY_JSON = stringPreferencesKey("search_history_json")
        val STORE_VISITS_JSON = stringPreferencesKey("store_visits_json")
        val FILTER_QUERY = stringPreferencesKey("filter_query")
        val FILTER_STORE = stringPreferencesKey("filter_store")
        val FILTER_CATEGORY = stringPreferencesKey("filter_category")
        val FILTER_PRICE_TIER = stringPreferencesKey("filter_price_tier")
        val FILTER_MIN_PRICE = stringPreferencesKey("filter_min_price")
        val FILTER_MAX_PRICE = stringPreferencesKey("filter_max_price")
        val FILTER_MIN_RATING = stringPreferencesKey("filter_min_rating")
        val FILTER_SORT = stringPreferencesKey("filter_sort")
    }

    val favoriteIds: Flow<Set<String>> = context.souqDataStore.data.map { prefs ->
        prefs[Keys.FAVORITE_IDS] ?: emptySet()
    }

    val searchHistory: Flow<List<String>> = context.souqDataStore.data.map { prefs ->
        parseHistory(prefs[Keys.SEARCH_HISTORY_JSON])
    }

    val storeVisitCounts: Flow<Map<String, Int>> = context.souqDataStore.data.map { prefs ->
        parseStoreVisits(prefs[Keys.STORE_VISITS_JSON])
    }

    val cachedFilters: Flow<CachedFilterSnapshot> = context.souqDataStore.data.map { prefs ->
        CachedFilterSnapshot(
            searchQuery = prefs[Keys.FILTER_QUERY].orEmpty(),
            selectedStore = prefs[Keys.FILTER_STORE]?.let { raw ->
                StoreSource.entries.firstOrNull { it.name == raw }
            },
            selectedCategory = prefs[Keys.FILTER_CATEGORY]?.let { raw ->
                ProductCategory.entries.firstOrNull { it.name == raw }
            },
            priceTier = prefs[Keys.FILTER_PRICE_TIER]?.let { raw ->
                PriceTier.entries.firstOrNull { it.name == raw }
            } ?: PriceTier.ALL,
            minPriceInput = prefs[Keys.FILTER_MIN_PRICE].orEmpty(),
            maxPriceInput = prefs[Keys.FILTER_MAX_PRICE].orEmpty(),
            minRating = prefs[Keys.FILTER_MIN_RATING]?.toDoubleOrNull() ?: 0.0,
            sortOption = prefs[Keys.FILTER_SORT]?.let { raw ->
                SortOption.entries.firstOrNull { it.name == raw }
            } ?: SortOption.RELEVANCE,
        )
    }

    suspend fun toggleFavorite(productId: String) {
        context.souqDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_IDS]?.toMutableSet() ?: mutableSetOf()
            if (!current.add(productId)) {
                current.remove(productId)
            }
            prefs[Keys.FAVORITE_IDS] = current
        }
    }

    suspend fun recordStoreVisit(store: StoreSource) {
        context.souqDataStore.edit { prefs ->
            val map = parseStoreVisits(prefs[Keys.STORE_VISITS_JSON]).toMutableMap()
            map[store.name] = (map[store.name] ?: 0) + 1
            prefs[Keys.STORE_VISITS_JSON] = encodeStoreVisits(map)
        }
    }

    suspend fun addSearchHistory(query: String) {
        val cleaned = query.trim()
        if (cleaned.length < 2) return
        context.souqDataStore.edit { prefs ->
            val existing = parseHistory(prefs[Keys.SEARCH_HISTORY_JSON]).toMutableList()
            existing.removeAll { it.equals(cleaned, ignoreCase = true) }
            existing.add(0, cleaned)
            val trimmed = existing.take(MAX_HISTORY_ITEMS)
            prefs[Keys.SEARCH_HISTORY_JSON] = encodeHistory(trimmed)
        }
    }

    suspend fun removeSearchHistoryItem(query: String) {
        context.souqDataStore.edit { prefs ->
            val existing = parseHistory(prefs[Keys.SEARCH_HISTORY_JSON]).toMutableList()
            existing.removeAll { it == query }
            prefs[Keys.SEARCH_HISTORY_JSON] = encodeHistory(existing)
        }
    }

    suspend fun clearSearchHistory() {
        context.souqDataStore.edit { prefs ->
            prefs.remove(Keys.SEARCH_HISTORY_JSON)
        }
    }

    suspend fun saveFilterSnapshot(snapshot: CachedFilterSnapshot) {
        context.souqDataStore.edit { prefs ->
            prefs[Keys.FILTER_QUERY] = snapshot.searchQuery
            if (snapshot.selectedStore != null) {
                prefs[Keys.FILTER_STORE] = snapshot.selectedStore.name
            } else {
                prefs.remove(Keys.FILTER_STORE)
            }
            if (snapshot.selectedCategory != null) {
                prefs[Keys.FILTER_CATEGORY] = snapshot.selectedCategory.name
            } else {
                prefs.remove(Keys.FILTER_CATEGORY)
            }
            prefs[Keys.FILTER_PRICE_TIER] = snapshot.priceTier.name
            prefs[Keys.FILTER_MIN_PRICE] = snapshot.minPriceInput
            prefs[Keys.FILTER_MAX_PRICE] = snapshot.maxPriceInput
            prefs[Keys.FILTER_MIN_RATING] = snapshot.minRating.toString()
            prefs[Keys.FILTER_SORT] = snapshot.sortOption.name
        }
    }

    private fun parseHistory(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val value = array.optString(i)
                    if (value.isNotBlank()) add(value)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeHistory(items: List<String>): String {
        val array = JSONArray()
        items.forEach { array.put(it) }
        return array.toString()
    }

    private fun parseStoreVisits(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, Int>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                result[key] = obj.optInt(key, 0)
            }
            result
        }.getOrDefault(emptyMap())
    }

    private fun encodeStoreVisits(map: Map<String, Int>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    companion object {
        private const val MAX_HISTORY_ITEMS = 8
    }
}
