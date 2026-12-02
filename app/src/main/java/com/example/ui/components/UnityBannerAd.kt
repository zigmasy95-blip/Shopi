package com.example.ui.components

import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ads.UnityAdManager
import com.example.ads.findActivity
import com.unity3d.services.banners.BannerErrorInfo
import com.unity3d.services.banners.BannerView
import com.unity3d.services.banners.UnityBannerSize

/**
 * مكوّن بانر إعلاني حقيقي من Unity Ads (غير AdMob):
 * يجرّب معرّفات المواضع القياسية تلقائياً، ويظهر فقط بعد تحميل الإعلان الفعلي.
 */
@Composable
fun UnityBannerAd(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val isInitialized by UnityAdManager.isInitialized.collectAsStateWithLifecycle()

    if (!UnityAdManager.isConfigured || !isInitialized || activity == null) {
        return
    }

    val candidates = UnityAdManager.bannerPlacementCandidates
    var candidateIndex by remember { mutableIntStateOf(0) }
    var isBannerLoaded by remember { mutableStateOf(false) }

    val currentPlacementId = candidates.getOrNull(candidateIndex) ?: return

    val bannerView = remember(activity, currentPlacementId) {
        BannerView(
            activity,
            currentPlacementId,
            UnityBannerSize(320, 50),
        ).apply {
            listener = object : BannerView.Listener() {
                override fun onBannerLoaded(bannerAdView: BannerView?) {
                    isBannerLoaded = true
                }

                override fun onBannerFailedToLoad(
                    bannerAdView: BannerView?,
                    errorInfo: BannerErrorInfo?,
                ) {
                    isBannerLoaded = false
                    val isMissingPlacement = errorInfo?.errorMessage
                        ?.contains("Placement not found", ignoreCase = true) == true
                    if (isMissingPlacement) {
                        if (candidateIndex + 1 < candidates.size) {
                            candidateIndex++
                        } else {
                            Log.i(
                                "UnityBannerAd",
                                "No banner placement found in Unity Dashboard for Game ID ${UnityAdManager.gameId}.",
                            )
                            candidateIndex = candidates.size
                        }
                    }
                }
            }
            load()
        }
    }

    DisposableEffect(bannerView) {
        onDispose {
            bannerView.destroy()
        }
    }

    AnimatedVisibility(
        visible = isBannerLoaded,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("unity_banner_ad"),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                Text(
                    text = stringResource(R.string.ad_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AndroidView(
                        factory = { bannerView },
                    )
                }
            }
        }
    }
}
