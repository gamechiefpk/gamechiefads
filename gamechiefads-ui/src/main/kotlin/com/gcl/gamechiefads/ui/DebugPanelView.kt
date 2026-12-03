package com.gcl.gamechiefads.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.gcl.gamechiefads.AdLog
import com.gcl.gamechiefads.BannerListener
import com.gcl.gamechiefads.BannerType
import com.gcl.gamechiefads.DebugFault
import com.gcl.gamechiefads.GamechiefAds
import com.gcl.gamechiefads.InterstitialListener
import com.gcl.gamechiefads.Placements
import com.gcl.gamechiefads.RewardListener

/**
 * The debug panel: Logs (live library trace), Setup (the setup check), Config (live pacing state, the current rules, and a box to try a rules JSON like Firebase would
 * send) and Test (conditions like no fill or a slow network, whole flows in one tap, "run all" checks with a result list, and a button for every ad type). Debug builds only: it is opened by GamechiefAds.showDebugPanel (a bottom sheet) or
 * GamechiefAds.openQaScreen (full screen). Built in code, no XML.
 */
internal class DebugPanelView(private val activity: Activity) : LinearLayout(activity) {
    private val dp = resources.displayMetrics.density
    private val content = FrameLayout(activity)
    private val tabs = LinearLayout(activity)
    private val logText = mono()
    private val logScroll = ScrollView(activity)
    private val tabViews = LinkedHashMap<String, View>()
    private val tabButtons = LinkedHashMap<String, TextView>()
    private lateinit var adFrame: FrameLayout
    private val config = mono()
    private val setup = mono()
    private val flags = mono()
    private val health = mono()
    private val results = mono()
    private var validation: List<String> = emptyList()
    private val resultLines = ArrayList<String>()
    private val faultLabel = TextView(activity).apply { setTextColor(0xFFFFCC80.toInt()); textSize = 12f; setPadding(0, px(2), 0, px(2)) }
    private val handler = Handler(Looper.getMainLooper())
    private var currentTab = "Logs"
    private val liveRefresh = object : Runnable {
        override fun run() {
            if (currentTab == "Config") refreshFlags()
            if (currentTab == "Health") refreshHealth()
            handler.postDelayed(this, 1000)
        }
    }

    init {
        orientation = VERTICAL
        setBackgroundColor(0xFF1B1B1F.toInt())
        val title = TextView(activity).apply {
            text = "GamechiefAds debug (debug builds only)"; setTextColor(Color.WHITE); textSize = 15f; typeface = Typeface.DEFAULT_BOLD
            setPadding(px(16), px(12), px(16), px(4))
        }
        addView(title)
        tabs.orientation = HORIZONTAL
        addView(tabs, LayoutParams(-1, -2))
        addView(content, LayoutParams(-1, 0, 1f))

        tab("Logs", logTab())
        tab("Setup", setupTab())
        tab("Config", configTab())
        tab("Health", healthTab())
        tab("Test", testTab())
        show("Logs")
    }

    // ---- tabs

    private fun tab(name: String, view: View) {
        tabViews[name] = view
        content.addView(view, FrameLayout.LayoutParams(-1, -1))
        val b = TextView(activity).apply {
            text = name; gravity = Gravity.CENTER; setTextColor(0xFFAAAAAA.toInt()); textSize = 14f; setPadding(0, px(10), 0, px(10))
            setOnClickListener { show(name) }
        }
        tabButtons[name] = b
        tabs.addView(b, LayoutParams(0, -2, 1f))
    }

    private fun show(name: String) {
        currentTab = name
        tabViews.forEach { (n, v) -> v.visibility = if (n == name) VISIBLE else GONE }
        tabButtons.forEach { (n, b) -> b.setTextColor(if (n == name) Color.WHITE else 0xFFAAAAAA.toInt()); b.setTypeface(null, if (n == name) Typeface.BOLD else Typeface.NORMAL) }
        when (name) {
            "Setup" -> refreshSetup()
            "Config" -> refreshConfig()
            "Health" -> refreshHealth()
        }
    }

    // ---- logs

    private fun logTab(): View {
        val col = LinearLayout(activity).apply { orientation = VERTICAL }
        val row = LinearLayout(activity)
        row.addView(small("Copy") {
            (activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("GamechiefAds log", logText.text))
        })
        row.addView(small("Clear") { AdLog.clear(); logText.text = "" })
        col.addView(row)
        logScroll.addView(logText)
        col.addView(logScroll, LayoutParams(-1, 0, 1f))
        logText.text = AdLog.snapshot().joinToString("\n")
        logScroll.post { logScroll.fullScroll(FOCUS_DOWN) }
        return col
    }

    private fun appendLog(line: String) {
        logText.append("\n$line")
        if (logText.lineCount > AdLog.MAX_LINES + 50) logText.text = AdLog.snapshot().joinToString("\n")
        logScroll.post { logScroll.fullScroll(FOCUS_DOWN) }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        AdLog.listener = { line -> post { appendLog(line) } }
        handler.postDelayed(liveRefresh, 1000)
    }

    override fun onDetachedFromWindow() {
        AdLog.listener = null
        handler.removeCallbacksAndMessages(null)
        super.onDetachedFromWindow()
    }

    // ---- setup + config

    private fun setupTab(): View = ScrollView(activity).apply { addView(setup) }

    private fun refreshSetup() {
        val r = GamechiefAds.checkSetup()
        setup.text = if (r.isEmpty()) "Setup check: nothing to report. All good." else r.joinToString("\n\n")
    }

    /** Fill rate, speed and last result of every placement and unit of this session (see GamechiefAds.debugHealth). */
    private fun healthTab(): View {
        val col = LinearLayout(activity).apply { orientation = VERTICAL }
        col.addView(ScrollView(activity).apply { addView(health) }, LayoutParams(-1, 0, 1f))
        col.addView(small("Reset numbers") { GamechiefAds.debugResetHealth(); refreshHealth() })
        return col
    }

    private fun refreshHealth() {
        health.text = "AD HEALTH (this session)\n\n" + GamechiefAds.debugHealth().joinToString("\n")
    }

    private fun configTab(): View {
        val col = LinearLayout(activity).apply { orientation = VERTICAL }
        val scroll = ScrollView(activity).apply { addView(LinearLayout(activity).apply { orientation = VERTICAL; addView(flags); addView(config) }) }
        col.addView(scroll, LayoutParams(-1, 0, 1f))
        val box = EditText(activity).apply {
            hint = "{\"placements\":{\"splash\":{\"double\":true}}}"; setHintTextColor(0xFF777777.toInt()); setTextColor(Color.WHITE); textSize = 12f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE; setBackgroundColor(0xFF2A2A30.toInt()); setPadding(px(8), px(8), px(8), px(8))
        }
        col.addView(box, LayoutParams(-1, -2).apply { setMargins(px(8), px(4), px(8), 0) })
        val row = LinearLayout(activity)
        row.addView(small("Apply rules JSON") {
            val text = box.text.toString()
            // typos the app would ignore quietly are shown first (same checker as the gamechiefAdsValidateRules Gradle task)
            validation = if (text.isBlank()) emptyList() else GamechiefAds.validateRules(text).ifEmpty { listOf("Rules check: no problems.") }
            validation.forEach { AdLog.note("rules check: $it") }
            GamechiefAds.applyRemoteConfig(text.ifBlank { null }); AdLog.note("rules JSON applied from the debug panel"); refreshConfig()
        })
        row.addView(small("Clear") { GamechiefAds.applyRemoteConfig(null); box.setText(""); validation = emptyList(); AdLog.note("rules JSON cleared"); refreshConfig() })
        col.addView(row)
        return col
    }

    private fun refreshConfig() {
        refreshFlags()
        config.text = (validation + GamechiefAds.debugConfig()).joinToString("\n\n")
    }

    /** The live pacing state (refreshed every second while the Config tab is open). */
    private fun refreshFlags() {
        val intro = IntroPager.bigAdCount(GamechiefAds.getRemoteBoolean(IntroPager.ENABLE_KEY, false), GamechiefAds.getRemoteLong(IntroPager.REMOTE_KEY, 0))
        flags.text = "STATE (live)\n" + GamechiefAds.debugState().joinToString("\n") +
            "\ntest mode=${GamechiefAds.isTestMode()}   Firebase intro big ads=$intro   exit dialog ad=${GamechiefAds.getRemoteString("exitDialogAdType", "banner")}\n"
    }

    // ---- test

    private fun testTab(): View {
        val col = LinearLayout(activity).apply { orientation = VERTICAL; setPadding(px(8), px(4), px(8), px(8)) }
        fun section(t: String) = col.addView(TextView(activity).apply { text = t; setTextColor(0xFF8AB4F8.toInt()); textSize = 12f; setPadding(0, px(10), 0, px(2)) })
        fun action(label: String, run: () -> Unit) = col.addView(small(label) { AdLog.note("test: $label"); run() }, LayoutParams(-1, -2))
        fun step(label: String, s: Step) = col.addView(small(label) { AdLog.note("test: $label"); runStep(s) }, LayoutParams(-1, -2))

        section("Conditions (test the failure paths without going offline)")
        val cond = LinearLayout(activity)
        cond.addView(small("Normal") { setFault(DebugFault.NONE) })
        cond.addView(small("No fill") { setFault(DebugFault.NO_FILL) })
        cond.addView(small("Slow 8 s") { setFault(DebugFault.SLOW) })
        col.addView(cond)
        col.addView(faultLabel)
        updateFaultLabel()
        action("Reset pacing (next random ad is due now)") { GamechiefAds.debugResetPacing() }
        action("Premium ON / OFF") { GamechiefAds.setPremium(!GamechiefAds.isPremium()); AdLog.note("premium=${GamechiefAds.isPremium()}") }
        action("Test mode (Google test ids) ON / OFF") { GamechiefAds.setTestMode(!GamechiefAds.isTestMode()) }
        action("Open Google Ad Inspector") { GamechiefAds.openAdInspector() }

        section("Consent (GDPR / UMP): results appear in the Logs tab")
        action("Region: EEA (form must show)") { GamechiefAds.setDebugConsent(com.gcl.gamechiefads.DebugConsent.EEA); AdLog.note("consent test: region forced to EEA, use the next button") }
        action("Region: outside the EEA (no form)") { GamechiefAds.setDebugConsent(com.gcl.gamechiefads.DebugConsent.NOT_EEA); AdLog.note("consent test: region forced outside the EEA") }
        action("Region: the real one") { GamechiefAds.setDebugConsent(com.gcl.gamechiefads.DebugConsent.NONE); AdLog.note("consent test: real region") }
        action("Forget consent and run the form NOW") { GamechiefAds.debugRunConsent(activity) { r -> AdLog.note("consent test finished: $r") } }
        action("Show consent status") { GamechiefAds.debugConsentStatus(activity).forEach { AdLog.note("consent: $it") } }

        section("Whole flows, one tap (same calls and tags as a real app)")
        action("Splash flow: banner, Start button, ad, next screen once") { DebugFlows.splash(activity) }
        action("Intro flow: pages, small native, full-screen ad pages") { DebugFlows.intro(activity) }
        action("Exit dialog flow (preloaded, banner or native by Firebase)") { DebugFlows.exitDialog(activity) }

        section("Run everything (a result list appears under the preview box)")
        action("Run all banners and natives (about a minute)") { runAll(inlineSteps()) }
        action("Run the full-screen tour (you close each ad)") { GamechiefAds.debugResetPacing(); runAll(fullScreenSteps()) }

        section("One by one: banners and natives (shown in the box at the top)")
        for (s in inlineSteps()) step(s.label, s)
        action("Native: medium on the intro placement") { AdsUi.loadNativeAd(fresh(), Placements.INTRO_NATIVE, NativeSize.MEDIUM) }

        section("One by one: full-screen ads")
        for (s in fullScreenSteps()) step(s.label, s)
        action("Random interstitial DOUBLE (if a second unit exists)") { GamechiefAds.loadRandomInterstitialAd(activity, true, null) }
        action("Splash interstitial") { GamechiefAds.loadSplashInterstitialAd(activity) { ads -> ads.show(activity) { AdLog.note("splash test finished") } } }
        // the preview box and the results stay on top so a loaded banner or native is seen without scrolling
        adFrame = FrameLayout(activity)
        return LinearLayout(activity).apply {
            orientation = VERTICAL
            addView(adFrame, LayoutParams(-1, -2))
            addView(results, LayoutParams(-1, -2))
            addView(ScrollView(activity).apply { addView(col) }, LayoutParams(-1, 0, 1f))
        }
    }

    // ---- fault, steps and results

    private fun setFault(f: DebugFault) {
        GamechiefAds.setDebugFault(f)
        AdLog.note("condition: $f")
        updateFaultLabel()
    }

    private fun updateFaultLabel() {
        faultLabel.text = when (GamechiefAds.getDebugFault()) {
            DebugFault.NONE -> "Condition: normal"
            DebugFault.NO_FILL -> "Condition: NO FILL (every request finds no ad). Back to Normal when you are done."
            DebugFault.SLOW -> "Condition: SLOW (every request waits 8 s first). Back to Normal when you are done."
        }
    }

    /** One test: starts something and says when it ended through [Finish]. [timeoutMs] protects the run from a step that never answers. */
    private class Step(val label: String, val timeoutMs: Long, val start: (Finish) -> Unit)

    private fun interface Finish {
        fun done(ok: Boolean, info: String)
    }

    private fun runStep(step: Step, onEnd: () -> Unit = {}) {
        val t0 = SystemClock.elapsedRealtime()
        var finished = false
        lateinit var timeout: Runnable
        val finish = Finish { ok, info ->
            if (!finished) {
                finished = true
                handler.removeCallbacks(timeout)
                report(step.label, ok, SystemClock.elapsedRealtime() - t0, info)
                onEnd()
            }
        }
        timeout = Runnable { finish.done(false, "no answer in ${step.timeoutMs / 1000}s") }
        handler.postDelayed(timeout, step.timeoutMs)
        runCatching { step.start(finish) }.onFailure { finish.done(false, "error: $it") }
    }

    private fun runAll(steps: List<Step>) {
        resultLines.clear()
        fun go(i: Int) {
            if (i >= steps.size) { report("DONE", true, 0, "${steps.size} checks, see above"); return }
            runStep(steps[i]) { go(i + 1) }
        }
        go(0)
    }

    private fun report(label: String, ok: Boolean, ms: Long, info: String) {
        val line = "${if (ok) "OK  " else "FAIL"} $label${if (ms > 0) "  ${ms}ms" else ""}${if (info.isNotEmpty()) "  ($info)" else ""}"
        AdLog.note("result: $line")
        resultLines += line
        results.text = resultLines.takeLast(RESULT_LINES).joinToString("\n")
    }

    private fun bannerStep(label: String, load: (FrameLayout, BannerListener) -> Unit) = Step(label, 20_000) { f ->
        load(fresh(), object : BannerListener {
            override fun onLoaded() = f.done(true, "")
            override fun onFailed(reason: String) = f.done(false, reason)
        })
    }

    private fun nativeStep(label: String, load: (FrameLayout, NativeAdTemplateView.Listener) -> Unit) = Step(label, 20_000) { f ->
        load(fresh(), object : NativeAdTemplateView.Listener {
            override fun onLoaded() = f.done(true, "")
            override fun onFailed(reason: String) = f.done(false, reason)
        })
    }

    private fun inlineSteps(): List<Step> = listOf(
        bannerStep("Banner (floors)") { c, l -> GamechiefAds.loadBannerAd(c, l) },
        bannerStep("Banner (no floors)") { c, l -> GamechiefAds.loadBannerAd(c, false, l) },
        bannerStep("Banner collapsible bottom") { c, l -> GamechiefAds.loadBannerAd(c, BannerType.COLLAPSIBLE_BOTTOM, true, l) },
        bannerStep("Splash banner (large)") { c, l -> GamechiefAds.loadSplashBannerAd(c, l) },
        bannerStep("Exit banner") { c, l -> GamechiefAds.loadExitBannerAd(c, l) },
        nativeStep("Native: language (small media)") { c, l -> AdsUi.loadLanguageNativeAd(c, l) },
        nativeStep("Native: intro (small media)") { c, l -> AdsUi.loadIntroNativeAd(c, l) },
    )

    private fun fullScreenSteps(): List<Step> = listOf(
        Step("Random interstitial", 120_000) { f ->
            GamechiefAds.loadRandomInterstitialAd(activity, object : InterstitialListener {
                var why = ""
                override fun onNotShown(reason: String) { why = reason }
                override fun onComplete(wasShown: Boolean) = f.done(wasShown, if (wasShown) "shown and closed" else "not shown: $why")
            })
        },
        Step("Rewarded", 120_000) { f ->
            GamechiefAds.loadRewardedAd(activity, object : RewardListener {
                var why = ""
                override fun onNotAvailable(reason: String) { why = reason }
                override fun onComplete(rewarded: Boolean) = f.done(rewarded, if (rewarded) "reward earned" else if (why.isNotEmpty()) "not available: $why" else "closed before the reward")
            })
        },
        Step("Full-screen native", 120_000) { f ->
            AdsUi.loadFullScreenNativeAd(activity, object : InterstitialListener {
                var why = ""
                override fun onNotShown(reason: String) { why = reason }
                override fun onComplete(wasShown: Boolean) = f.done(wasShown, if (wasShown) "shown and closed" else "not shown: $why")
            })
        },
        Step("Splash ad (Firebase splashType)", 120_000) { f ->
            GamechiefAds.loadSplashAd(activity) { ads ->
                val has = ads.hasAd()
                ads.show(activity) { f.done(has, if (has) "shown and closed" else "no ad, the screen still moved on") }
            }
        },
    )

    private fun fresh(): FrameLayout {
        val f = FrameLayout(activity)
        adFrame.removeAllViews()
        adFrame.addView(f, LayoutParams(-1, -2))
        return f
    }

    // ---- small helpers

    private companion object {
        const val RESULT_LINES = 9
    }

    private fun px(v: Int) = (v * dp).toInt()

    private fun mono() = TextView(activity).apply {
        typeface = Typeface.MONOSPACE; textSize = 11f; setTextColor(0xFFE0E0E0.toInt()); setPadding(px(10), px(6), px(10), px(6)); setTextIsSelectable(true)
    }

    private fun small(label: String, click: () -> Unit) = Button(activity).apply {
        text = label; isAllCaps = false; textSize = 12f; setOnClickListener { click() }
        layoutParams = ViewGroup.MarginLayoutParams(-2, -2)
    }
}
