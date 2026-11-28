package com.dzchange.devise

import android.app.Activity
import android.view.View
import android.widget.FrameLayout
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Publicité Google AdMob : une bannière en bas de l'écran.
 * Le consentement (Europe…) est demandé avant toute pub.
 * Sans services Google (certains Huawei, Fire), l'appli marche normalement, sans pub.
 */
object Ads {
    private lateinit var consent: ConsentInformation
    private val started = AtomicBoolean(false)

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
}
