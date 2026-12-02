package com.example.ads

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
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
 * - يقرأ معرّف اللعبة UNITY_GAME_ID ومعرّفات المواضع الاختيارية بأمان من BuildConfig.
 * - يدعم التبديل التلقائي بين أسماء المواضع القياسية (Banner_Android / banner، وInterstitial_Android / video)
 *   إذا كان مشروع Unity يستخدم التسمية القديمة أو لم تُنشأ المواضع بعد دون تكرار أخطاء مزعجة.
 */
object UnityAdManager {

    private const val TAG = "UnityAdManager"
    private const val INTERSTITIAL_TRIGGER_INTERVAL = 4

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    val bannerPlacementCandidates: List<String> by lazy {
        listOf(
            BuildConfig.UNITY_BANNER_PLACEMENT_ID.trim(),
            "Banner_Android",
            "banner",
            "Android_Banner",
            "DefaultBanner",
        ).filter { it.isNotEmpty() }.distinct()
    }

    private val interstitialPlacementCandidates: List<String> by lazy {
        listOf(
            BuildConfig.UNITY_INTERSTITIAL_PLACEMENT_ID.trim(),
            "Interstitial_Android",
            "video",
            "interstitial",
            "Android_Interstitial",
            "DefaultInterstitial",
        ).filter { it.isNotEmpty() }.distinct()
    }

    @Volatile
    private var activeInterstitialPlacement: String? = null
    @Volatile
    private var interstitialCandidateIndex = 0
    @Volatile
    private var interstitialUnavailableForSession = false
    @Volatile
    private var isInterstitialLoading = false
    @Volatile
    private var isInterstitialReady = false
    private var interactionCount = 0

    val gameId: String
        get() = BuildConfig.UNITY_GAME_ID.trim()

    val isConfigured: Boolean
        get() = gameId.isNotEmpty() && gameId != "YOUR_UNITY_GAME_ID"

    fun initialize(context: Context) {
        if (!isConfigured) {
            Log.i(TAG, "UNITY_GAME_ID is not configured yet in Secrets; skipping Unity Ads init.")
            return
        }
        if (UnityAds.isInitialized) {
            _isInitialized.value = true
            preloadInterstitial()
            return
        }

        UnityAds.initialize(
            context.applicationContext,
            gameId,
            BuildConfig.DEBUG,
            object : IUnityAdsInitializationListener {
                override fun onInitializationComplete() {
                    Log.d(TAG, "Unity Ads initialized successfully.")
                    _isInitialized.value = true
                    preloadInterstitial()
                }

                override fun onInitializationFailed(
                    error: UnityAds.UnityAdsInitializationError?,
                    message: String?,
                ) {
                    Log.w(TAG, "Unity Ads init failed: $error - $message")
                    _isInitialized.value = false
                }
            },
        )
    }

    fun preloadInterstitial() {
        if (!isConfigured || !_isInitialized.value || interstitialUnavailableForSession || isInterstitialLoading) {
            return
        }

        val placementId = activeInterstitialPlacement
            ?: interstitialPlacementCandidates.getOrNull(interstitialCandidateIndex)
            ?: run {
                interstitialUnavailableForSession = true
                return
            }

        isInterstitialLoading = true
        UnityAds.load(
            placementId,
            object : IUnityAdsLoadListener {
                override fun onUnityAdsAdLoaded(loadedPlacementId: String?) {
                    isInterstitialLoading = false
                    isInterstitialReady = true
                    activeInterstitialPlacement = loadedPlacementId ?: placementId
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

                    if (isMissingPlacement && activeInterstitialPlacement == null) {
                        interstitialCandidateIndex++
                        if (interstitialCandidateIndex < interstitialPlacementCandidates.size) {
                            preloadInterstitial()
                        } else {
                            interstitialUnavailableForSession = true
                            Log.i(
                                TAG,
                                "No interstitial placement found in Unity Dashboard for Game ID $gameId. " +
                                    "Create an Ad Unit (e.g. Interstitial_Android) under Monetization -> Placements.",
                            )
                        }
                    } else if (isMissingPlacement) {
                        interstitialUnavailableForSession = true
                        Log.i(TAG, "Interstitial placement '$placementId' not found on Unity server.")
                    } else {
                        Log.w(TAG, "Interstitial failed to load ($placementId): $error - $message")
                    }
                }
            },
        )
    }

    fun maybeShowInterstitial(activity: Activity?) {
        if (activity == null || !isConfigured || !_isInitialized.value || interstitialUnavailableForSession) {
            return
        }
        interactionCount++
        if (interactionCount % INTERSTITIAL_TRIGGER_INTERVAL != 0) return

        val placementToShow = activeInterstitialPlacement
        if (isInterstitialReady && placementToShow != null) {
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
