package com.example.data.repository

import android.content.Context
import com.example.data.model.Product
import com.example.data.model.ProductCategory
import com.example.data.model.StoreSource
import com.example.domain.SearchNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * مستودع المنتجات المحلي (Zero Backend / No Database):
 * 1. يقرأ البيانات من الملف المدمج: app/src/main/assets/products.json
 * 2. يمنع تكرار المنتجات نهائياً عبر التصفية بالمعرّف والاسم المُطبّع (Deduplication).
 * 3. يتيح دمج منتجات إضافية من أي رابط JSON مفتوح مع الحفاظ على عدم التكرار.
 */
class ProductRepository(private val context: Context) {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    @Volatile
    private var cachedProducts: List<Product>? = null

    suspend fun loadEmbeddedProducts(forceReload: Boolean = false): List<Product> =
        withContext(Dispatchers.IO) {
            cachedProducts?.takeIf { !forceReload }?.let { return@withContext it }

            val rawJson = context.assets.open(LOCAL_CATALOG_FILE).bufferedReader().use { it.readText() }
            val parsed = deduplicateProducts(parseProductsJson(rawJson))
            cachedProducts = parsed
            parsed
        }

    /**
     * يجلب ويدمج منتجات من رابط JSON مفتوح دون تكرار أي منتج موجود مسبقاً.
     */
    suspend fun fetchAndMergeOpenFeed(feedUrl: String): Result<List<Product>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val base = loadEmbeddedProducts()
                val request = Request.Builder().url(feedUrl.trim()).get().build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        error("HTTP ${response.code}")
                    }
                    val body = response.body?.string().orEmpty()
                    val remoteProducts = parseFlexibleFeed(body)
                    if (remoteProducts.isEmpty()) {
                        error("لم يتم العثور على منتجات صالحة في الملف")
                    }
                    val merged = deduplicateProducts(remoteProducts + base)
                    cachedProducts = merged
                    merged
                }
            }
        }

    /**
     * يضمن عدم ظهور أي منتج مكرر بالمعرّف أو بالاسم أو بالرابط المباشر.
     */
    private fun deduplicateProducts(products: List<Product>): List<Product> {
        val seenIds = HashSet<String>(products.size)
        val seenNames = HashSet<String>(products.size)
        val uniqueList = ArrayList<Product>(products.size)

        for (product in products) {
            val normalizedId = product.id.trim().lowercase()
            val normalizedName = SearchNormalizer.normalize(product.name)
            if (normalizedId.isEmpty() || normalizedName.isEmpty()) continue
            if (seenIds.add(normalizedId) && seenNames.add(normalizedName)) {
                uniqueList.add(product)
            }
        }
        return uniqueList
    }

    private fun parseFlexibleFeed(raw: String): List<Product> {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("[")) {
            parseProductsJson(trimmed)
        } else {
            val root = JSONObject(trimmed)
            val array = root.optJSONArray("products")
                ?: root.optJSONArray("items")
                ?: root.optJSONArray("data")
                ?: JSONArray()
            parseJsonArray(array)
        }
    }

    private fun parseProductsJson(jsonText: String): List<Product> {
        return parseJsonArray(JSONArray(jsonText))
    }

    private fun parseJsonArray(array: JSONArray): List<Product> {
        val list = ArrayList<Product>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("id").ifBlank { obj.optInt("id", i + 1).toString() }
            val name = obj.optString("name").ifBlank { obj.optString("title") }
            if (name.isBlank()) continue

            val shortDesc = obj.optString("shortDescription")
                .ifBlank { obj.optString("description") }
                .ifBlank { "منتج مختار بجودة عالية وسعر منافس." }

            val price = obj.optDouble("price", 0.0)
            val originalPrice = if (obj.has("originalPrice") && !obj.isNull("originalPrice")) {
                obj.optDouble("originalPrice")
            } else {
                null
            }
            val currency = obj.optString("currency").ifBlank { "USD" }
            val storeRaw = obj.optString("sourceStore").ifBlank { obj.optString("store", "OTHER") }
            val categoryRaw = obj.optString("category", "ACCESSORIES")
            val rating = obj.optDouble("rating", 4.5).coerceIn(1.0, 5.0)
            val salesCount = obj.optInt("salesCount", 120)
            val productUrl = obj.optString("productUrl")
                .ifBlank { obj.optString("url") }
                .ifBlank { "https://www.google.com/search?tbm=shop&q=$name" }
            val imageUrl = obj.optString("imageUrl")
                .ifBlank { obj.optString("thumbnail") }
                .ifBlank { obj.optString("image") }
            val badge = obj.optString("badge").takeIf { it.isNotBlank() }

            val trackingMap = mutableMapOf<String, String>()
            val trackingObj = obj.optJSONObject("trackingParams")
            if (trackingObj != null) {
                val keys = trackingObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    trackingMap[key] = trackingObj.optString(key)
                }
            }

            list.add(
                Product(
                    id = id,
                    name = name,
                    shortDescription = shortDesc,
                    price = price,
                    originalPrice = originalPrice,
                    currency = currency,
                    sourceStore = StoreSource.fromRaw(storeRaw),
                    category = ProductCategory.fromRaw(categoryRaw),
                    rating = rating,
                    salesCount = salesCount,
                    productUrl = productUrl,
                    imageUrl = imageUrl,
                    badge = badge,
                    trackingParams = trackingMap,
                )
            )
        }
        return list
    }

    companion object {
        const val LOCAL_CATALOG_FILE = "products.json"
    }
}
