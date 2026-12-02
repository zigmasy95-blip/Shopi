package com.example.domain

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.model.Product

/**
 * مساعد فتح روابط المتاجر الخارجية بأمان:
 * - يمرر معلمات التتبع الاختيارية (UTM + trackingParams) دون تعطيل أو تشويه الرابط الأصلي.
 * - يفتح الرابط في المتصفح الخارجي الافتراضي عبر Intent.ACTION_VIEW.
 */
object UrlLauncher {

    fun buildTargetUrl(
        rawUrl: String,
        trackingParams: Map<String, String> = emptyMap(),
    ): Uri {
        val baseUri = Uri.parse(rawUrl)
        val builder = baseUri.buildUpon()
        val existingKeys = baseUri.queryParameterNames

        val defaultTracking = mapOf(
            "utm_source" to "souqplus_app",
            "utm_medium" to "referral",
        )

        val combinedParams = defaultTracking + trackingParams
        combinedParams.forEach { (key, value) ->
            if (key.isNotBlank() && value.isNotBlank() && !existingKeys.contains(key)) {
                builder.appendQueryParameter(key, value)
            }
        }
        return builder.build()
    }

    fun buildTargetUrl(product: Product): Uri =
        buildTargetUrl(product.productUrl, product.trackingParams)

    fun openExternalUrl(
        context: Context,
        rawUrl: String,
        trackingParams: Map<String, String> = emptyMap(),
    ): Boolean {
        return try {
            val uri = buildTargetUrl(rawUrl, trackingParams)
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openProductStore(context: Context, product: Product): Boolean =
        openExternalUrl(context, product.productUrl, product.trackingParams)
}
