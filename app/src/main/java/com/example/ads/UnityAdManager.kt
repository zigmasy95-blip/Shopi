package com.example.ads

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.BuildConfig
import com.unity3d.ads.IUnityAdsInitializationListener
import com.unity3d.ads.IUnityAdsLoadListener
import com.unity3d.ads.IUnityAdsShowListener
import com.unity3d.ads.UnityAds
import com.unity3d.ads.UnityAdsShowOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * مدير الإعلانات عبر Unity Ads (بديل AdMob):
 * - يقرأ UNITY_GAME_ID ومعرّفات المواضع من BuildConfig (المُحقنة عبر Secrets).
 * - لا يخمن أسماء مواضع غير موجودة، ولا يهيئ الحزمة أو يطلب إعلانات قبل إعداد موضع Waterfall صالح
 *   (غير مواضع المزايدة BP_* التي تتطلب وسيط Mediation).
 */
object UnityAdManager {

    private const val TAG = "UnityAdManager"
    private const val INTERSTITIAL_TRIGGER_INTERVAL = 4

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    val bannerPlacementId: String?
        get() = sanitizeWaterfallPlacement(BuildConfig.UNITY_BANNER_PLACEMENT_ID)

    private val interstitialPlacementId: String?
        get() = sanitizeWaterfallPlacement(BuildConfig.UNITY_INTERSTITIAL_PLACEMENT_ID)

    @Volatile
    private var appContext: Context? = null
    @Volatile
    private var isInitializing = false
    @Volatile
    private var interstitialUnavailableForSession = false
    @Volatile
    private var isInterstitialLoading = false
    @Volatile
    private var isInterstitialReady = false
    private var consecutiveFailures = 0
    private var interactionCount = 0

    val gameId: String
        get() = BuildConfig.UNITY_GAME_ID.trim()

    val isConfigured: Boolean
        get() = gameId.isNotEmpty() &&
            gameId != "YOUR_UNITY_GAME_ID" &&
            (bannerPlacementId != null || interstitialPlacementId != null)

    private fun sanitizeWaterfallPlacement(raw: String): String? {
        val cleaned = raw.trim()
        if (cleaned.isEmpty() ||
            cleaned == "YOUR_UNITY_BANNER_PLACEMENT_ID" ||
            cleaned == "YOUR_UNITY_INTERSTITIAL_PLACEMENT_ID" ||
            cleaned.startsWith("BP_", ignoreCase = true)
        ) {
            return null
        }
        return cleaned
    }

    fun isNetworkAvailable(context: Context): Boolean {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE)
            as? ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun initialize(context: Context) {
        appContext = context.applicationContext
        if (!isConfigured) {
            val rawBanner = BuildConfig.UNITY_BANNER_PLACEMENT_ID.trim()
            val rawInterstitial = BuildConfig.UNITY_INTERSTITIAL_PLACEMENT_ID.trim()
            if (rawBanner.startsWith("BP_", ignoreCase = true) ||
                rawInterstitial.startsWith("BP_", ignoreCase = true)
            ) {
                Log.i(
                    TAG,
                    "Unity placement uses Bidding prefix (BP_*), which requires Mediation; skipping direct Unity Ads load.",
                )
            } else {
                Log.i(
                    TAG,
                    "Unity Ads Game ID or Waterfall placements not configured in Secrets; skipping init.",
                )
            }
            return
        }
        if (UnityAds.isInitialized) {
            isInitializing = false
            _isInitialized.value = true
            preloadInterstitial()
            return
        }
        if (isInitializing) return
        if (!isNetworkAvailable(context)) {
            Log.i(TAG, "Network unavailable; deferring Unity Ads initialization.")
            return
        }

        isInitializing = true
        UnityAds.initialize(
            context.applicationContext,
            gameId,
            BuildConfig.DEBUG,
            object : IUnityAdsInitializationListener {
                override fun onInitializationComplete() {
                    isInitializing = false
                    _isInitialized.value = true
                    preloadInterstitial()
                }

                override fun onInitializationFailed(
                    error: UnityAds.UnityAdsInitializationError?,
                    message: String?,
                ) {
                    isInitializing = false
                    Log.w(TAG, "Unity Ads init failed: $error - $message")
                    _isInitialized.value = false
                }
            },
        )
    }

    fun preloadInterstitial() {
        val ctx = appContext
        val placementId = interstitialPlacementId ?: return
        if (!isConfigured ||
            !_isInitialized.value ||
            !UnityAds.isInitialized ||
            interstitialUnavailableForSession ||
            isInterstitialLoading
        ) {
            return
        }
        if (ctx != null && !isNetworkAvailable(ctx)) {
            return
        }

        isInterstitialLoading = true
        UnityAds.load(
            placementId,
            object : IUnityAdsLoadListener {
                override fun onUnityAdsAdLoaded(loadedPlacementId: String?) {
                    isInterstitialLoading = false
                    isInterstitialReady = true
                    consecutiveFailures = 0
                }

                override fun onUnityAdsFailedToLoad(
                    failedPlacementId: String?,
                    error: UnityAds.UnityAdsLoadError?,
                    message: String?,
                ) {
                    isInterstitialLoading = false
                    isInterstitialReady = false

                    val isMissingPlacement = error == UnityAds.UnityAdsLoadError.INVALID_ARGUMENT ||
                        message?.contains("Placement not found", ignoreCase = true) == true

                    if (isMissingPlacement) {
                        interstitialUnavailableForSession = true
                        Log.i(
                            TAG,
                            "Placement '$placementId' not found on Unity Dashboard; pausing interstitial loads.",
                        )
                    } else {
                        consecutiveFailures++
                        Log.w(TAG, "Interstitial failed to load ($placementId): $error - $message")
                        if (consecutiveFailures >= 2) {
                            interstitialUnavailableForSession = true
                        }
                    }
                }
            },
        )
    }

    fun maybeShowInterstitial(activity: Activity?) {
        val placementToShow = interstitialPlacementId ?: return
        if (activity == null || !isConfigured || interstitialUnavailableForSession) {
            return
        }
        if (!_isInitialized.value) {
            initialize(activity)
            return
        }
        interactionCount++
        if (interactionCount % INTERSTITIAL_TRIGGER_INTERVAL != 0) return

        if (isInterstitialReady) {
            isInterstitialReady = false
            UnityAds.show(
                activity,
                placementToShow,
                UnityAdsShowOptions(),
                object : IUnityAdsShowListener {
                    override fun onUnityAdsShowFailure(
                        placementId: String?,
                        error: UnityAds.UnityAdsShowError?,
                        message: String?,
                    ) {
                        preloadInterstitial()
                    }

                    override fun onUnityAdsShowStart(placementId: String?) = Unit
                    override fun onUnityAdsShowClick(placementId: String?) = Unit

                    override fun onUnityAdsShowComplete(
                        placementId: String?,
                        state: UnityAds.UnityAdsShowCompletionState?,
                    ) {
                        preloadInterstitial()
                    }
                },
            )
        } else {
            preloadInterstitial()
        }
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
