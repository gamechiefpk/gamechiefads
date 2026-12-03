package com.gcl.gamechiefads

/** Immutable snapshot of everything [AdPolicy] needs to decide. */
internal data class AdContext(
    val premium: Boolean,
    val adShowing: Boolean,
    val lastShownAtMs: Long?,
    val screensSinceAd: Int,
    val nowMs: Long,
    val screenName: String?,
    /** When the last app-open ad was closed (null = never). Interstitials stay quiet for [quietAfterAppOpenMs] after it. */
    val lastAppOpenClosedAtMs: Long? = null,
    val quietAfterAppOpenMs: Long = 0,
    /** Full-screen ads shown in the last hour / day and the limits (0 = no limit): see [AdCap]. */
    val shownLastHour: Int = 0,
    val shownLastDay: Int = 0,
    val maxPerHour: Int = 0,
    val maxPerDay: Int = 0,
)
