package com.example.ads

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.R
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

tailrec fun Context?.findAdActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findAdActivity()
    else -> null
}

/**
 * Centralized, leak-safe Google AdMob manager for DG Snake Royale.
 * Uses the exact AdMob App & Unit IDs configured in strings.xml.
 */
object RoyalAdsManager {
    private const val TAG = "RoyalAdsManager"

    private val mainHandler = Handler(Looper.getMainLooper())
    private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var initialized = false
    private var appContext: Context? = null
    private var rewardedAd: RewardedAd? = null
    private var retryAttempt = 0

    private val _rewardedReady = MutableStateFlow(false)
    val rewardedReady: StateFlow<Boolean> = _rewardedReady.asStateFlow()

    private val _rewardedLoading = MutableStateFlow(false)
    val rewardedLoading: StateFlow<Boolean> = _rewardedLoading.asStateFlow()

    fun initialize(context: Context) {
        if (initialized) return
        val appCtx = context.applicationContext
        appContext = appCtx
        initialized = true

        initScope.launch {
            try {
                MobileAds.initialize(appCtx) { status ->
                    Log.d(TAG, "AdMob initialized: ${status.adapterStatusMap.keys}")
                    mainHandler.post { preloadRewarded(appCtx) }
                }
            } catch (e: Exception) {
                initialized = false
                Log.w(TAG, "AdMob init notice: ${e.message}")
            }
        }
    }

    fun onNetworkAvailable(context: Context) {
        val appCtx = context.applicationContext
        if (!initialized) {
            initialize(appCtx)
        } else {
            retryAttempt = 0
            preloadRewarded(appCtx)
        }
    }

    fun preloadRewarded(context: Context? = appContext) {
        val ctx = context?.applicationContext ?: return
        if (rewardedAd != null || _rewardedLoading.value) return
        val unitId = try {
            ctx.getString(R.string.admob_rewarded_id)
        } catch (_: Exception) {
            return
        }

        _rewardedLoading.value = true
        mainHandler.post {
            try {
                RewardedAd.load(
                    ctx,
                    unitId,
                    AdRequest.Builder().build(),
                    object : RewardedAdLoadCallback() {
                        override fun onAdLoaded(ad: RewardedAd) {
                            rewardedAd = ad
                            retryAttempt = 0
                            _rewardedLoading.value = false
                            _rewardedReady.value = true
                            Log.d(TAG, "Rewarded ad ready")
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            rewardedAd = null
                            _rewardedLoading.value = false
                            _rewardedReady.value = false
                            Log.w(TAG, "Rewarded load failed: ${error.message}")
                            if (retryAttempt < 3) {
                                val delayMs = when (retryAttempt) {
                                    0 -> 4_000L
                                    1 -> 12_000L
                                    else -> 25_000L
                                }
                                retryAttempt += 1
                                mainHandler.postDelayed({ preloadRewarded(ctx) }, delayMs)
                            }
                        }
                    }
                )
            } catch (e: Exception) {
                _rewardedLoading.value = false
                _rewardedReady.value = false
                Log.w(TAG, "Rewarded load error: ${e.message}")
            }
        }
    }

    /**
     * Shows a preloaded RewardedAd.
     * Grants reward strictly inside OnUserEarnedRewardListener.
     */
    fun showRewardedAd(
        context: Context,
        onEarnedReward: () -> Unit,
        onDismissedWithoutReward: () -> Unit = {},
        onUnavailable: () -> Unit = {}
    ) {
        val activity = context.findAdActivity()
        val ad = rewardedAd
        if (activity == null || ad == null) {
            retryAttempt = 0
            preloadRewarded(context)
            onUnavailable()
            return
        }

        var earned = false
        rewardedAd = null
        _rewardedReady.value = false

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                preloadRewarded(activity)
                if (!earned) onDismissedWithoutReward()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                Log.w(TAG, "Rewarded failed to show: ${adError.message}")
                preloadRewarded(activity)
                onUnavailable()
            }
        }

        try {
            ad.show(activity) { rewardItem ->
                Log.d(TAG, "Reward earned: ${rewardItem.amount} ${rewardItem.type}")
                earned = true
                onEarnedReward()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Exception showing rewarded ad: ${e.message}")
            preloadRewarded(activity)
            onUnavailable()
        }
    }

    fun loadNativeAd(
        context: Context,
        onLoaded: (NativeAd) -> Unit,
        onFailed: (String) -> Unit = {}
    ) {
        val appCtx = context.applicationContext
        val unitId = try {
            appCtx.getString(R.string.admob_native_id)
        } catch (_: Exception) {
            onFailed("Missing native ad unit ID")
            return
        }

        try {
            val adLoader = AdLoader.Builder(appCtx, unitId)
                .forNativeAd { nativeAd -> onLoaded(nativeAd) }
                .withAdListener(object : AdListener() {
                    override fun onAdFailedToLoad(error: LoadAdError) {
                        Log.w(TAG, "Native ad failed: ${error.message}")
                        onFailed(error.message)
                    }
                })
                .withNativeAdOptions(
                    NativeAdOptions.Builder()
                        .setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT)
                        .build()
                )
                .build()
            adLoader.loadAd(AdRequest.Builder().build())
        } catch (e: Exception) {
            Log.w(TAG, "Native load exception: ${e.message}")
            onFailed(e.message ?: "Error loading ad")
        }
    }
}
