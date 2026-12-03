package com.gcl.gamechiefads

import kotlinx.coroutines.CoroutineScope

/** Wires the real controllers to fakes: no SDK, no Android, virtual time via the given scope. */
internal class Rig(scope: CoroutineScope, var config: AdsConfig, var gateReady: Boolean = true) {
    var fault = DebugFault.NONE
    var now = 1_000_000L
    val state = AdState()
    val activity = TestActivity()
    val screens = FakeScreens(activity)
    var loaderUi: AdLoaderUi? = null

    val loads = mutableListOf<String>()
    var loadBehavior: suspend (String) -> FullScreenAd? = { FakeAd(it) }
    private val source: suspend (String) -> FullScreenAd? = { unit -> loads += unit; loadBehavior(unit) }
    val interstitialLoads = mutableListOf<String>()
    private val interstitialSource: suspend (String) -> FullScreenAd? = { unit -> interstitialLoads += unit; loadBehavior(unit) }

    val noAdToasts = mutableListOf<String>()
    val noAdCalls: Int get() = noAdToasts.size
    private val noAdNotice = NoAdNotice({ config }, { loaderUi }) { noAdToasts += it }
    val cooldown = NoFillCooldown({ now }, { config.noFillRetrySeconds })

    val pool = AdPool(clock = { now })
    val appOpenPool = AdPool(clock = { now })
    private val pipeline = AdLoadPipeline({ config }, { gateReady }, debug = false, fault = { fault })
    private val shower = FullScreenShower(state, { now }, scope)

    val interstitial = InterstitialController(
        state, { config }, pool, pipeline, shower, screens, scope, { now }, { loaderUi }, source, cooldown, noAdNotice,
    )
    val rewarded = RewardedController(state, { config }, pipeline, shower, screens, scope, { now }, { loaderUi }, source, cooldown, noAdNotice)
    val random = RandomInterstitialTrigger(state, { config }, screens, interstitial, scope, { now })
    val splash = SplashFlow(state, { config }, pipeline, shower, screens, scope, source, interstitialSource) { now }
    val appOpen = AppOpenController(state, { config }, appOpenPool, pipeline, shower, screens, scope, { now }, source, cooldown)
}
