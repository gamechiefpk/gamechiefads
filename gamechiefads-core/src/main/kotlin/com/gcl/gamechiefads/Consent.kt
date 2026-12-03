package com.gcl.gamechiefads

import android.app.Activity
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

/**
 * UMP wrapper: update consent info, show the form if required, answer "may I request ads?".
 * Fail open on errors: falls back to the last known canRequestAds(). Callers add a timeout.
 * Must be called on the main thread.
 */
internal class Consent {
    /** QA only (debug builds): pretend to be in the EEA or outside it. Set by GamechiefAds.setDebugConsent, ignored in release. */
    @Volatile var debugMode: DebugConsent = DebugConsent.NONE

    /** UMP test-device id of THIS device (MD5 of ANDROID_ID, upper-case hex), so the debug region works without copying it from logcat. */
    private fun testDeviceId(activity: Activity): String {
        val id = android.provider.Settings.Secure.getString(activity.contentResolver, android.provider.Settings.Secure.ANDROID_ID) ?: ""
        return java.security.MessageDigest.getInstance("MD5").digest(id.toByteArray()).joinToString("") { "%02X".format(it) }
    }

    /** QA only: forget the saved consent so the form can show again. */
    fun reset(activity: Activity) {
        runCatching { UserMessagingPlatform.getConsentInformation(activity).reset() }
    }

    /** QA only: readable status lines. */
    fun status(activity: Activity): List<String> = runCatching {
        val i = UserMessagingPlatform.getConsentInformation(activity)
        val s = when (i.consentStatus) {
            com.google.android.ump.ConsentInformation.ConsentStatus.REQUIRED -> "REQUIRED (the form must be shown)"
            com.google.android.ump.ConsentInformation.ConsentStatus.NOT_REQUIRED -> "NOT_REQUIRED (outside the regulated regions)"
            com.google.android.ump.ConsentInformation.ConsentStatus.OBTAINED -> "OBTAINED (the user answered)"
            else -> "UNKNOWN (not asked yet)"
        }
        listOf("consent status: $s", "can request ads: ${i.canRequestAds()}   form available: ${i.isConsentFormAvailable}   privacy options needed: ${i.privacyOptionsRequirementStatus}", "debug region: $debugMode")
    }.getOrElse { listOf("consent status unavailable: $it") }


    suspend fun gather(activity: Activity, appId: String?, underAge: Boolean = false): Boolean =
        suspendCancellableCoroutine { c ->
            val info = UserMessagingPlatform.getConsentInformation(activity)
            val done = AtomicBoolean(false)
            fun finish() {
                if (done.compareAndSet(false, true) && c.isActive) c.resume(safeCanRequest(activity))
            }
            try {
                val params = ConsentRequestParameters.Builder()
                    .setTagForUnderAgeOfConsent(underAge)
                    .apply {
                        val geo = when (debugMode) {
                            DebugConsent.EEA -> ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA
                            DebugConsent.NOT_EEA -> ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_NOT_EEA
                            DebugConsent.NONE -> null
                        }
                        if (geo != null) setConsentDebugSettings(ConsentDebugSettings.Builder(activity).setDebugGeography(geo).addTestDeviceHashedId(testDeviceId(activity)).build())
                    }
                    .apply { if (!appId.isNullOrBlank()) setAdMobAppId(appId) }
                    .build()
                info.requestConsentInfoUpdate(
                    activity, params,
                    {
                        AdLog.d("consent") { "info updated, status=${info.consentStatus}, formAvailable=${info.isConsentFormAvailable}" }
                        UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { err ->
                            if (err != null) AdLog.d("consent") { "form error: ${err.errorCode} ${err.message}" }
                            finish()
                        }
                    },
                    { err ->
                        AdLog.d("consent") { "info update failed: ${err.errorCode} ${err.message}" }
                        finish()
                    },
                )
            } catch (t: Throwable) {
                finish()
            }
        }

    private fun safeCanRequest(activity: Activity): Boolean =
        try { UserMessagingPlatform.getConsentInformation(activity).canRequestAds() } catch (t: Throwable) { false }
}
