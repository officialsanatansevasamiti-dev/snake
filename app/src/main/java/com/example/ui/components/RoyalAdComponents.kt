package com.example.ui.components

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.ads.RoyalAdsManager
import com.example.ui.theme.RoyalTheme
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView

/**
 * Anchored adaptive Banner Ad styled subtly to match the Royal theme.
 * Collapses gracefully when unavailable or offline so users never see an empty box.
 */
@Composable
fun RoyalBannerAd(
    modifier: Modifier = Modifier
) {
    if (LocalInspectionMode.current) return

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val extras = RoyalTheme.extras
    val adUnitId = remember(context) { context.getString(R.string.admob_banner_id) }
    var isLoaded by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        val adWidthDp = maxWidth.value.toInt().coerceAtLeast(320)
        val adView = remember(adUnitId, adWidthDp) {
            AdView(context).apply {
                this.adUnitId = adUnitId
                setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, adWidthDp))
                adListener = object : AdListener() {
                    override fun onAdLoaded() {
                        isLoaded = true
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        isLoaded = false
                    }
                }
                loadAd(AdRequest.Builder().build())
            }
        }

        DisposableEffect(lifecycleOwner, adView) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> adView.resume()
                    Lifecycle.Event.ON_PAUSE -> adView.pause()
                    else -> {}
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                adView.destroy()
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isLoaded) extras.hudScrim.copy(alpha = 0.94f) else androidx.compose.ui.graphics.Color.Transparent),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isLoaded) {
                HorizontalDivider(
                    thickness = 0.7.dp,
                    color = extras.borderGold.copy(alpha = 0.35f)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isLoaded) Modifier.padding(top = 2.dp) else Modifier.height(0.dp)),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { adView },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/**
 * Policy-compliant Native Advanced Ad seamlessly integrated as a RoyalCard.
 * Collapses smoothly to 0 height if no ad is loaded, keeping UI clean and distraction-free.
 */
@Composable
fun RoyalNativeAdCard(
    showMedia: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (LocalInspectionMode.current) return

    val context = LocalContext.current
    val extras = RoyalTheme.extras
    val colors = MaterialTheme.colorScheme
    var loadedAd by remember { mutableStateOf<NativeAd?>(null) }

    DisposableEffect(context) {
        var disposed = false
        RoyalAdsManager.loadNativeAd(
            context = context,
            onLoaded = { ad ->
                if (disposed) {
                    ad.destroy()
                } else {
                    loadedAd?.destroy()
                    loadedAd = ad
                }
            }
        )
        onDispose {
            disposed = true
            loadedAd?.destroy()
            loadedAd = null
        }
    }

    val currentAd = loadedAd
    AnimatedVisibility(
        visible = currentAd != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        if (currentAd != null) {
            val headlineColor = colors.onSurface.toArgb()
            val bodyColor = colors.onSurfaceVariant.toArgb()
            val accentColor = extras.gold.toArgb()
            val badgeBgColor = extras.goldBright.toArgb()
            val badgeTextColor = if (extras.isDark) 0xFF1B1003.toInt() else 0xFF231502.toInt()
            val ctaBgColor = extras.gold.toArgb()

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = extras.surfaceGlass,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, extras.borderGold.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            ) {
                AndroidView(
                    factory = { ctx ->
                        LayoutInflater.from(ctx)
                            .inflate(R.layout.ad_royal_native, null, false) as NativeAdView
                    },
                    update = { adView ->
                        val badgeView = adView.findViewById<TextView>(R.id.ad_badge)
                        val advertiserView = adView.findViewById<TextView>(R.id.ad_advertiser)
                        val iconView = adView.findViewById<ImageView>(R.id.ad_app_icon)
                        val headlineView = adView.findViewById<TextView>(R.id.ad_headline)
                        val bodyView = adView.findViewById<TextView>(R.id.ad_body)
                        val mediaView = adView.findViewById<MediaView>(R.id.ad_media)
                        val priceView = adView.findViewById<TextView>(R.id.ad_price)
                        val ctaView = adView.findViewById<Button>(R.id.ad_call_to_action)

                        badgeView.setBackgroundColor(badgeBgColor)
                        badgeView.setTextColor(badgeTextColor)

                        headlineView.setTextColor(headlineColor)
                        headlineView.text = currentAd.headline
                        adView.headlineView = headlineView

                        if (currentAd.body.isNullOrBlank()) {
                            bodyView.visibility = View.GONE
                        } else {
                            bodyView.visibility = View.VISIBLE
                            bodyView.setTextColor(bodyColor)
                            bodyView.text = currentAd.body
                        }
                        adView.bodyView = bodyView

                        val adv = currentAd.advertiser
                        if (adv.isNullOrBlank()) {
                            advertiserView.visibility = View.GONE
                        } else {
                            advertiserView.visibility = View.VISIBLE
                            advertiserView.setTextColor(bodyColor)
                            advertiserView.text = adv
                        }
                        adView.advertiserView = advertiserView

                        val icon = currentAd.icon
                        if (icon == null) {
                            iconView.visibility = View.GONE
                        } else {
                            iconView.visibility = View.VISIBLE
                            iconView.setImageDrawable(icon.drawable)
                        }
                        adView.iconView = iconView

                        if (showMedia && currentAd.mediaContent != null) {
                            mediaView.visibility = View.VISIBLE
                            mediaView.mediaContent = currentAd.mediaContent
                            adView.mediaView = mediaView
                        } else {
                            mediaView.visibility = View.GONE
                        }

                        val metaText = listOfNotNull(
                            currentAd.price?.takeIf { it.isNotBlank() },
                            currentAd.store?.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        if (metaText.isEmpty()) {
                            priceView.visibility = View.GONE
                        } else {
                            priceView.visibility = View.VISIBLE
                            priceView.setTextColor(accentColor)
                            priceView.text = metaText
                        }
                        adView.priceView = priceView

                        val cta = currentAd.callToAction
                        if (cta.isNullOrBlank()) {
                            ctaView.visibility = View.GONE
                        } else {
                            ctaView.visibility = View.VISIBLE
                            ctaView.text = cta
                            ctaView.backgroundTintList = ColorStateList.valueOf(ctaBgColor)
                            ctaView.setTextColor(badgeTextColor)
                        }
                        adView.callToActionView = ctaView

                        adView.setNativeAd(currentAd)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/**
 * Optional, non-intrusive Rewarded Perk card on the Main Menu.
 * Lets players willingly watch a short video to begin their next match with 2x gem score for 45s.
 */
@Composable
fun RoyalRewardBoostCard(
    boostActive: Boolean,
    adReady: Boolean,
    onWatchAd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = RoyalTheme.extras
    RoyalCard(
        goldBorder = boostActive || adReady,
        onClick = if (!boostActive) onWatchAd else null,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (boostActive) extras.online.copy(alpha = 0.2f) else extras.gold.copy(alpha = 0.18f))
                    .border(
                        1.dp,
                        if (boostActive) extras.online else extras.goldBright,
                        RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (boostActive) Icons.Default.CheckCircle else Icons.Default.Bolt,
                    contentDescription = null,
                    tint = if (boostActive) extras.online else extras.goldBright,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (boostActive) stringResource(R.string.ad_boost_active)
                    else stringResource(R.string.ad_boost_start_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (boostActive) extras.online else extras.goldBright,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (boostActive) "Active automatically when you press Play Now"
                    else if (adReady) stringResource(R.string.ad_boost_start_subtitle)
                    else "Preparing reward video… tap to retry",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!boostActive) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (adReady) extras.gold else extras.surfaceElevated
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.OndemandVideo,
                            contentDescription = "Watch ad",
                            tint = if (adReady) extras.hudScrim else extras.gold,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (adReady) "2×" else "…",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (adReady) extras.hudScrim else extras.gold
                        )
                    }
                }
            }
        }
    }
}
