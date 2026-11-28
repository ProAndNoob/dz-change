package com.dzchange.devise

import android.app.Activity
import android.view.View
import android.widget.FrameLayout
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import android.os.SystemClock
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Publicité Google AdMob : une bannière en bas de l'écran, et une pub plein écran
 * après une action terminée (copier, inverser, changer de marché…), au plus une toutes les
 * [INTERSTITIAL_EVERY_MS] et jamais dans la première minute (règles AdMob : pas de pub surprise).
 * Le consentement (Europe…) est demandé avant toute pub.
 * Sans services Google (certains Huawei, Fire), l'appli marche normalement, sans pub.
 */
object Ads {
    private lateinit var consent: ConsentInformation
    private val started = AtomicBoolean(false)
    private const val INTERSTITIAL_EVERY_MS = 2 * 60_000L
    private var interstitial: InterstitialAd? = null
    private var lastShown = SystemClock.elapsedRealtime() - INTERSTITIAL_EVERY_MS + 60_000L

    fun start(activity: Activity, banner: FrameLayout) {
        runCatching {
            consent = UserMessagingPlatform.getConsentInformation(activity)
            consent.requestConsentInfoUpdate(activity, ConsentRequestParameters.Builder().build(), {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { _ -> init(activity, banner) }
            }, { _ -> init(activity, banner) })
            // Consentement déjà donné lors d'une ouverture précédente : on n'attend pas.
            if (consent.canRequestAds()) init(activity, banner)
        }
    }

    private fun init(activity: Activity, banner: FrameLayout) {
        if (!consent.canRequestAds() || activity.isFinishing) return
        runCatching {
            if (started.compareAndSet(false, true)) MobileAds.initialize(activity.applicationContext) {}
            loadInterstitial(activity)
            if (banner.childCount > 0) return
            val view = AdView(activity).apply {
                adUnitId = BuildConfig.ADMOB_BANNER_ID
                val widthDp = (activity.resources.displayMetrics.run { widthPixels / density }).toInt()
                setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(activity, widthDp))
                adListener = object : AdListener() {
                    override fun onAdLoaded() { banner.visibility = View.VISIBLE }
                }
            }
            banner.addView(view)
            view.loadAd(AdRequest.Builder().build())
        }
    }

    private fun loadInterstitial(activity: Activity) {
        if (interstitial != null || !consent.canRequestAds()) return
        runCatching {
            InterstitialAd.load(activity, BuildConfig.ADMOB_INTERSTITIAL_ID, AdRequest.Builder().build(),
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) { interstitial = ad }
                    override fun onAdFailedToLoad(error: LoadAdError) { interstitial = null }
                })
        }
    }

    /** Pause naturelle signalée par la page : montre parfois une pub plein écran. */
    fun adBreak(activity: Activity) {
        if (!::consent.isInitialized || activity.isFinishing) return
        val ad = interstitial ?: return loadInterstitial(activity)
        if (SystemClock.elapsedRealtime() - lastShown < INTERSTITIAL_EVERY_MS) return
        interstitial = null
        lastShown = SystemClock.elapsedRealtime()
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { loadInterstitial(activity) }
            override fun onAdFailedToShowFullScreenContent(e: com.google.android.gms.ads.AdError) { loadInterstitial(activity) }
        }
        ad.show(activity)
    }
}
