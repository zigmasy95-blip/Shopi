package com.example.domain

import com.example.data.model.Product

/**
 * محرك التطبيع والبحث الذكي:
 * - يتجاهل التشكيل والمدّة وهمزات الألف (أ، إ، آ -> ا) والتاء المربوطة (ة -> ه) والألف المقصورة (ى -> ي)
 * - يتجاهل حالة الأحرف الإنجليزية (Case-insensitive) ويحوّل الأرقام العربية-الهندية إلى أرقام قياسية
 * - يعطي أولوية رقمية أعلى للتطابق في اسم المنتج ثم المتجر والتصنيف ثم الوصف
 */
object SearchNormalizer {

    private val diacriticsRegex = Regex("[\\u064B-\\u065F\\u0670\\u0640]")
    private val multiSpaceRegex = Regex("\\s+")

    fun normalize(input: String): String {
        if (input.isBlank()) return ""
        val builder = StringBuilder(input.length)
        val stripped = input.replace(diacriticsRegex, "").lowercase()
        for (ch in stripped) {
            val mapped = when (ch) {
                'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                'ة' -> 'ه'
                'ى' -> 'ي'
                'ؤ' -> 'و'
                'ئ' -> 'ي'
                '٠' -> '0'
                '١' -> '1'
                '٢' -> '2'
                '٣' -> '3'
                '٤' -> '4'
                '٥' -> '5'
                '٦' -> '6'
                '٧' -> '7'
                '٨' -> '8'
                '٩' -> '9'
                else -> ch
            }
            builder.append(mapped)
        }
        return builder.toString().replace(multiSpaceRegex, " ").trim()
    }

    /**
     * يحسب درجة صلة المنتج باستعلام البحث.
     * يرجع 0 إذا لم يطابق الاستعلام.
     */
    fun relevanceScore(product: Product, rawQuery: String): Int {
        val normalizedQuery = normalize(rawQuery)
        if (normalizedQuery.isEmpty()) return 1

        val tokens = normalizedQuery.split(" ").filter { it.isNotBlank() }
        if (tokens.isEmpty()) return 1

        val normName = normalize(product.name)
        val normDesc = normalize(product.shortDescription)
        val normStore = normalize(product.sourceStore.displayName + " " + product.sourceStore.keywords.joinToString(" "))
        val normCategory = normalize(product.category.displayName + " " + product.category.keywords.joinToString(" "))
        val normBadge = normalize(product.badge.orEmpty())

        var score = 0

        // تطابق العبارة الكاملة في الاسم له الأولوية القصوى
        if (normName == normalizedQuery) {
            score += 200
        } else if (normName.startsWith(normalizedQuery)) {
            score += 140
        } else if (normName.contains(normalizedQuery)) {
            score += 100
        }

        if (normStore.contains(normalizedQuery)) score += 60
        if (normCategory.contains(normalizedQuery)) score += 55
        if (normDesc.contains(normalizedQuery)) score += 35
        if (normBadge.contains(normalizedQuery)) score += 25

        // فحص تطابق الكلمات المفردة لدعم الاستعلامات متعددة الكلمات مثل: "سماعة temu"
        var matchedTokens = 0
        for (token in tokens) {
            var tokenMatched = false
            if (normName.contains(token)) {
                score += 40
                tokenMatched = true
            }
            if (normStore.contains(token)) {
                score += 28
                tokenMatched = true
            }
            if (normCategory.contains(token)) {
                score += 24
                tokenMatched = true
            }
            if (normDesc.contains(token)) {
                score += 12
                tokenMatched = true
            }
            if (tokenMatched) matchedTokens++
        }

        // يجب أن تطابق جميع الكلمات حقلًا واحدًا على الأقل عند كتابة أكثر من كلمة
        if (tokens.size > 1 && matchedTokens < tokens.size) {
            return 0
        }

        if (score == 0) return 0

        // تعزيز طفيف للمنتجات الأعلى تقييماً ومبيعاً عند تساوي الصلة
        val popularityBonus = ((product.rating - 4.0).coerceAtLeast(0.0) * 8).toInt() +
            (product.salesCount / 10000).coerceAtMost(5)
        return score + popularityBonus
    }
}
