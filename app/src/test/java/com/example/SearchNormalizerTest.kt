package com.example

import com.example.data.model.Product
import com.example.data.model.ProductCategory
import com.example.data.model.StoreSource
import com.example.domain.SearchNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchNormalizerTest {

    @Test
    fun normalize_handlesArabicHamzasDiacriticsAndEnglishCase() {
        assertEquals("اضاءه ذكيه", SearchNormalizer.normalize("إِضَاءَة ذَكِيّة"))
        assertEquals("temu سماعات", SearchNormalizer.normalize("  TEMU   سَمَاعات  "))
    }

    @Test
    fun relevanceScore_prioritizesTitleMatchOverDescriptionMatch() {
        val titleMatch = Product(
            id = "1",
            name = "سماعات لاسلكية",
            shortDescription = "جودة ممتازة",
            price = 19.0,
            currency = "USD",
            sourceStore = StoreSource.TEMU,
            category = ProductCategory.ELECTRONICS,
            rating = 4.8,
            salesCount = 5000,
            productUrl = "https://www.temu.com",
            imageUrl = "",
        )
        val descMatch = Product(
            id = "2",
            name = "محول صوتي",
            shortDescription = "متوافق مع سماعات الألعاب",
            price = 10.0,
            currency = "USD",
            sourceStore = StoreSource.ALIEXPRESS,
            category = ProductCategory.ACCESSORIES,
            rating = 4.8,
            salesCount = 5000,
            productUrl = "https://www.aliexpress.com",
            imageUrl = "",
        )

        val scoreTitle = SearchNormalizer.relevanceScore(titleMatch, "سماعات")
        val scoreDesc = SearchNormalizer.relevanceScore(descMatch, "سماعات")

        assertTrue(scoreTitle > scoreDesc)
        assertTrue(SearchNormalizer.relevanceScore(titleMatch, "سماعات temu") > 0)
        assertEquals(0, SearchNormalizer.relevanceScore(descMatch, "سماعات amazon"))
    }
}
