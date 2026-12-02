package com.example.data.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.StoreAliExpress
import com.example.ui.theme.StoreAlibaba
import com.example.ui.theme.StoreAmazon
import com.example.ui.theme.StoreGoogle
import com.example.ui.theme.StoreOther
import com.example.ui.theme.StoreShein
import com.example.ui.theme.StoreTemu
import java.net.URLEncoder

/**
 * نموذج المنتج الموحد داخل التطبيق.
 * لإضافة منتجات جديدة أو تعديل الروابط والأسعار بسهولة، يمكنك تعديل الملف:
 * app/src/main/assets/products.json
 */
@Immutable
data class Product(
    val id: String,
    val name: String,
    val shortDescription: String,
    val price: Double,
    val currency: String,
    val sourceStore: StoreSource,
    val category: ProductCategory,
    val rating: Double,
    val salesCount: Int,
    val productUrl: String,
    val imageUrl: String,
    val originalPrice: Double? = null,
    val badge: String? = null,
    val trackingParams: Map<String, String> = emptyMap(),
)

enum class StoreSource(
    val displayName: String,
    val brandColor: Color,
    val homepageUrl: String,
    val summaryArabic: String,
    val keywords: List<String>,
) {
    TEMU(
        displayName = "Temu",
        brandColor = StoreTemu,
        homepageUrl = "https://www.temu.com",
        summaryArabic = "أكبر خصومات فلاش يومية وشحن مجاني على الأدوات المنزلية والإكسسوارات.",
        keywords = listOf("temu", "تيمو"),
    ),
    ALIEXPRESS(
        displayName = "AliExpress",
        brandColor = StoreAliExpress,
        homepageUrl = "https://www.aliexpress.com",
        summaryArabic = "تشكيلة ضخمة وأسعار تنافسية مباشرة للإلكترونيات والأدوات التقنية.",
        keywords = listOf("aliexpress", "ali", "علي اكسبريس", "علي إكسبريس"),
    ),
    ALIBABA(
        displayName = "Alibaba",
        brandColor = StoreAlibaba,
        homepageUrl = "https://www.alibaba.com",
        summaryArabic = "أسعار المصنع والجملة للمعدات والكميات والأدوات الاحترافية.",
        keywords = listOf("alibaba", "علي بابا"),
    ),
    AMAZON(
        displayName = "Amazon",
        brandColor = StoreAmazon,
        homepageUrl = "https://www.amazon.com",
        summaryArabic = "موثوقية عالية ومراجعات موثقة وشحن سريع للعلامات العالمية.",
        keywords = listOf("amazon", "أمازون", "امازون"),
    ),
    SHEIN(
        displayName = "Shein",
        brandColor = StoreShein,
        homepageUrl = "https://www.shein.com",
        summaryArabic = "أحدث صيحات الملابس والأحذية والإكسسوارات بأسعار اقتصادية يومية.",
        keywords = listOf("shein", "شي ان", "شي إن"),
    ),
    GOOGLE_SHOPPING(
        displayName = "Google Shopping",
        brandColor = StoreGoogle,
        homepageUrl = "https://shopping.google.com",
        summaryArabic = "محرك جوجل لمقارنة الأسعار والعروض الحية عبر آلاف المتاجر العالمية.",
        keywords = listOf("google", "google shopping", "جوجل", "غوغل", "جوجل تسوق"),
    ),
    OTHER(
        displayName = "متجر خارجي",
        brandColor = StoreOther,
        homepageUrl = "https://shopping.google.com",
        summaryArabic = "عروض خارجية متنوعة من متاجر عالمية مختارة.",
        keywords = listOf("other", "متجر"),
    );

    fun buildSearchUrl(query: String): String {
        val encoded = runCatching { URLEncoder.encode(query.trim(), "UTF-8") }.getOrDefault("")
        if (encoded.isEmpty()) return homepageUrl
        return when (this) {
            TEMU -> "https://www.temu.com/search_result.html?search_key=$encoded"
            ALIEXPRESS -> "https://www.aliexpress.com/wholesale?SearchText=$encoded"
            ALIBABA -> "https://www.alibaba.com/trade/search?SearchText=$encoded"
            AMAZON -> "https://www.amazon.com/s?k=$encoded"
            SHEIN -> "https://www.shein.com/pdsearch/$encoded/"
            GOOGLE_SHOPPING, OTHER -> "https://www.google.com/search?tbm=shop&q=$encoded"
        }
    }

    companion object {
        fun fromRaw(raw: String): StoreSource {
            return entries.firstOrNull {
                it.name.equals(raw.trim(), ignoreCase = true) ||
                    it.displayName.equals(raw.trim(), ignoreCase = true)
            } ?: OTHER
        }
    }
}

enum class ProductCategory(
    val displayName: String,
    val keywords: List<String>,
) {
    ELECTRONICS("إلكترونيات", listOf("electronics", "tech", "إلكترونيات", "الكترونيات", "تقنية")),
    FASHION("ملابس", listOf("fashion", "clothing", "ملابس", "أزياء", "ازياء", "أحذية")),
    HOME("منزل", listOf("home", "kitchen", "منزل", "مطبخ", "ديكور", "إضاءة")),
    ACCESSORIES("إكسسوارات", listOf("accessories", "إكسسوارات", "اكسسوارات", "حقائب", "ساعات")),
    TOOLS("أدوات", listOf("tools", "diy", "أدوات", "ادوات", "صيانة", "معدات")),
    BEAUTY("جمال وعناية", listOf("beauty", "care", "جمال", "عناية", "بشرة", "شعر")),
    SPORTS("رياضة", listOf("sports", "fitness", "رياضة", "لياقة", "تمارين"));

    companion object {
        fun fromRaw(raw: String): ProductCategory {
            val normalized = raw.trim()
            return entries.firstOrNull {
                it.name.equals(normalized, ignoreCase = true) ||
                    it.displayName == normalized ||
                    it.keywords.any { kw -> kw.equals(normalized, ignoreCase = true) }
            } ?: ACCESSORIES
        }
    }
}

enum class SortOption(val label: String) {
    RELEVANCE("الأكثر صلة"),
    PRICE_LOW_HIGH("السعر: من الأقل للأعلى"),
    PRICE_HIGH_LOW("السعر: من الأعلى للأقل"),
    HIGHEST_RATED("الأعلى تقييماً"),
}

enum class PriceTier(
    val label: String,
    val minPrice: Double?,
    val maxPrice: Double?,
) {
    ALL("كل الأسعار", null, null),
    UNDER_15("أقل من 15$", null, 15.0),
    FROM_15_TO_35("15$ - 35$", 15.0, 35.0),
    OVER_35("أكثر من 35$", 35.0, null),
}
