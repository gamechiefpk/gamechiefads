package com.gcl.gamechiefads

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** The only shared mutable state of the library. Thread-safe; no Android imports. */
internal class AdState(val cap: AdCap = AdCap({ System.currentTimeMillis() })) {
    private val _premium = MutableStateFlow(false)
    private val _adShowing = MutableStateFlow(false)
    private val _lastShownAtMs = MutableStateFlow<Long?>(null)
    private val _screensSinceAd = MutableStateFlow(0)
    private val _autoRandom = MutableStateFlow(true)
    private val _lastAppOpenClosedAtMs = MutableStateFlow<Long?>(null)

    val lastAppOpenClosedAtMs: StateFlow<Long?> = _lastAppOpenClosedAtMs
    val premium: StateFlow<Boolean> = _premium
    val adShowing: StateFlow<Boolean> = _adShowing
    val lastShownAtMs: StateFlow<Long?> = _lastShownAtMs
    val screensSinceAd: StateFlow<Int> = _screensSinceAd
    /** The automatic random interstitial on/off switch (GamechiefAds.setAutoRandomInterstitialEnabled). */
    val autoRandom: StateFlow<Boolean> = _autoRandom

    fun setPremium(value: Boolean) {
        if (_premium.value != value) AdLog.d("state") { "premium=$value" }
        _premium.value = value
    }
    fun setAdShowing(value: Boolean) { _adShowing.value = value }

    /** An app-open ad (splash or on return) was closed: interstitials stay quiet for a while after this. */
    fun markAppOpenClosed(nowMs: Long) {
        _lastAppOpenClosedAtMs.value = nowMs
    }
    fun setAutoRandom(value: Boolean) {
        if (_autoRandom.value != value) AdLog.d("state") { "autoRandom=$value" }
        _autoRandom.value = value
    }

    /** QA: forget the gap, the quiet time and the screen counter, so the next random ad is due. */
    fun resetPacing() {
        _lastShownAtMs.value = null
        _lastAppOpenClosedAtMs.value = null
        _screensSinceAd.value = 0
        cap.clear()
    }

    /** Counts one resumed (non-excluded) screen. */
    fun onScreenResumed() {
        if (_autoRandom.value) _screensSinceAd.update { it + 1 } // paused = screens opened meanwhile do not count
    }

    /** Any ad (interstitial or app open) was shown: restarts the gap and the screen counter. */
    fun markShown(nowMs: Long) {
        _lastShownAtMs.value = nowMs
        _screensSinceAd.value = 0
        cap.record()
    }

    fun context(nowMs: Long, screenName: String?, quietAfterAppOpenMs: Long = 0, maxPerHour: Int = 0, maxPerDay: Int = 0) = AdContext(
        premium = _premium.value,
        adShowing = _adShowing.value,
        lastShownAtMs = _lastShownAtMs.value,
        screensSinceAd = _screensSinceAd.value,
        nowMs = nowMs,
        screenName = screenName,
        lastAppOpenClosedAtMs = _lastAppOpenClosedAtMs.value,
        quietAfterAppOpenMs = quietAfterAppOpenMs,
        shownLastHour = if (maxPerHour > 0) cap.lastHour() else 0,
        shownLastDay = if (maxPerDay > 0) cap.lastDay() else 0,
        maxPerHour = maxPerHour, maxPerDay = maxPerDay,
    )
}
