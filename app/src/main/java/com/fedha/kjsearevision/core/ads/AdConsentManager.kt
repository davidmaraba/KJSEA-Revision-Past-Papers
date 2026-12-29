package com.fedha.kjsearevision.core.ads

import android.app.Activity
import android.content.Context
import com.fedha.kjsearevision.BuildConfig
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Handles Google UMP consent and policy-safe, child-directed AdMob initialization.
 * Ads are strictly disabled in the PDF reading canvas (PRD Section 14.4).
 */
@Singleton
class AdConsentManager @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private val initialized = AtomicBoolean(false)
    private val _canRequestAds = MutableStateFlow(false)
    val canRequestAds: StateFlow<Boolean> = _canRequestAds.asStateFlow()

    val isEnabledForBuild: Boolean
        get() = BuildConfig.ENABLE_ADS && BuildConfig.ADMOB_BANNER_UNIT_ID.isNotBlank()

    fun gatherConsentAndInitialize(activity: Activity) {
        if (!isEnabledForBuild) return

        val params = ConsentRequestParameters.Builder()
            .setTagForUnderAgeOfConsent(true)
            .build()

        val consentInfo = UserMessagingPlatform.getConsentInformation(activity)
        consentInfo.requestConsentInfoUpdate(
            activity,
            params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                    if (consentInfo.canRequestAds()) {
                        initializeMobileAds()
                    }
                }
            },
            {
                if (consentInfo.canRequestAds()) {
                    initializeMobileAds()
                }
            }
        )

        if (consentInfo.canRequestAds()) {
            initializeMobileAds()
        }
    }

    private fun initializeMobileAds() {
        if (initialized.compareAndSet(false, true)) {
            val requestConfig = RequestConfiguration.Builder()
                .setTagForChildDirectedTreatment(RequestConfiguration.TAG_FOR_CHILD_DIRECTED_TREATMENT_TRUE)
                .setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_G)
                .build()
            MobileAds.setRequestConfiguration(requestConfig)
            MobileAds.initialize(context) {
                _canRequestAds.value = true
            }
        } else {
            _canRequestAds.value = true
        }
    }
}
