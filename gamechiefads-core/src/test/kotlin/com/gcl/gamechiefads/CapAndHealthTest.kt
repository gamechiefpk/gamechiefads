package com.gcl.gamechiefads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CapAndHealthTest {
    private var now = 10 * AdCap.DAY_MS
    private val kept = ArrayList<Long>()
    private val store = object : AdCap.Store {
        override fun load() = kept.toList()
        override fun save(times: List<Long>) { kept.clear(); kept.addAll(times) }
    }

    @Test fun capCountsHourAndDay() {
        val cap = AdCap({ now }, store)
        cap.record(); now += 30 * 60_000L; cap.record(); now += 40 * 60_000L // 70 min after the first
        assertEquals(1, cap.lastHour()); assertEquals(2, cap.lastDay())
        now += AdCap.DAY_MS
        assertEquals(0, cap.lastDay())
    }

    @Test fun capSurvivesRestartThroughTheStore() {
        AdCap({ now }, store).record()
        assertEquals(1, AdCap({ now }, store).lastHour())
    }

    @Test fun clearForgetsEverything() {
        val cap = AdCap({ now }, store); cap.record(); cap.clear()
        assertEquals(0, cap.lastDay()); assertTrue(kept.isEmpty())
    }

    private val rule = PlacementConfig("random", AdFormat.INTERSTITIAL, everyNScreens = 0, minGapSeconds = 0)
    private val ctx = AdContext(premium = false, adShowing = false, lastShownAtMs = null, screensSinceAd = 9, nowMs = 1L, screenName = "A")

    @Test fun policyDeniesAtTheHourlyLimit() {
        assertEquals(Decision.DENY_CAP, AdPolicy.evaluate(rule, ctx.copy(maxPerHour = 3, shownLastHour = 3)))
        assertEquals(Decision.ALLOW, AdPolicy.evaluate(rule, ctx.copy(maxPerHour = 3, shownLastHour = 2)))
        assertEquals(Decision.DENY_CAP, AdPolicy.evaluateClick(rule, ctx.copy(maxPerDay = 5, shownLastDay = 5), 1))
        assertEquals(Decision.ALLOW, AdPolicy.evaluateClick(rule, ctx.copy(maxPerDay = 0, shownLastDay = 99), 1)) // 0 = no limit
    }

    @Test fun explicitCallsIgnoreTheCap() =
        assertEquals(Decision.ALLOW, AdPolicy.evaluateExplicit(rule, ctx.copy(maxPerHour = 1, shownLastHour = 5)))

    @Test fun limitsComeFromJsonAndFirebaseKeys() {
        val base = AdsConfig.builder().randomInterstitialUnits("a").build()
        val j = RemoteOverrides.apply(base, """{"maxAdsPerHour":4,"maxAdsPerDay":20,"autoBanner":true,"autoBannerExclude":["VideoActivity"]}""")
        assertEquals(4, j.maxAdsPerHour); assertEquals(20, j.maxAdsPerDay); assertTrue(j.autoBanner); assertEquals(setOf("VideoActivity"), j.autoBannerExclude)
        val f = FlatRemote.apply(base, mapOf("maxInterstitialsPerHour" to "2", "maxInterstitialsPerDay" to "10", "autoBannerEnable" to "true")::get)
        assertEquals(2, f.maxAdsPerHour); assertEquals(10, f.maxAdsPerDay); assertTrue(f.autoBanner)
        assertEquals(0, base.maxAdsPerHour); assertEquals(false, base.autoBanner) // off by default
    }

    @Test fun stateRecordsEveryShownAdInTheCap() {
        val s = AdState(AdCap({ now }, null))
        s.markShown(1L); s.markShown(2L)
        assertEquals(2, s.context(3L, "A", 0, 5, 5).shownLastHour)
        s.resetPacing()
        assertEquals(0, s.context(3L, "A", 0, 5, 5).shownLastHour)
    }

    @Test fun healthShowsFillSpeedAndWeakUnits() {
        val st = AdStats()
        repeat(5) { st.recordUnit("random", "ca-app-pub-1111111111111111/2222222222", false, 3000) }
        st.recordUnit("random", "ca-app-pub-1111111111111111/3333333333", true, 800)
        st.recordPass("random", true, 4000)
        val text = st.lines().joinToString("\n")
        assertTrue(text, text.contains("random: 1 requests, 1 filled (100%)"))
        assertTrue(text, text.contains("WEAK"))
        assertTrue(text, text.contains("average 800 ms"))
        st.clear(); assertTrue(st.lines().single().startsWith("No ad was requested"))
    }
}
