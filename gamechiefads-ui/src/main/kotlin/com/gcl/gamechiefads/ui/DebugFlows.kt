package com.gcl.gamechiefads.ui

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.gcl.gamechiefads.AdLog
import com.gcl.gamechiefads.GamechiefAds
import com.gcl.gamechiefads.SplashStart

/**
 * Whole screens of an app, built in code, so a tester can walk a complete flow with one tap (debug builds only, used by the debug panel):
 * the splash with its Start button, the intro with its ads, the exit dialog. They use the same library calls and tags a real app uses.
 */
internal object DebugFlows {

    private fun fullScreen(activity: Activity, content: View): Dialog =
        Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen).apply { setContentView(content) }

    private fun text(activity: Activity, t: String, size: Float, color: Int = Color.WHITE) = TextView(activity).apply {
        text = t; textSize = size; setTextColor(color); gravity = Gravity.CENTER
    }

    /** The splash: large banner, a Start button that waits for the ad (tag gads_splash_button + gads_splash_loading), ad, next screen ONCE. */
    fun splash(activity: Activity) {
        val dp = activity.resources.displayMetrics.density
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setBackgroundColor(0xFF263238.toInt()) }
        root.addView(text(activity, "My App", 28f), LinearLayout.LayoutParams(-1, 0, 1f))
        val banner = FrameLayout(activity)
        root.addView(banner, LinearLayout.LayoutParams(-1, -2))
        val spinner = ProgressBar(activity).apply { tag = SplashStart.LOADING_TAG }
        root.addView(spinner, LinearLayout.LayoutParams((40 * dp).toInt(), (40 * dp).toInt()).apply { topMargin = (16 * dp).toInt() })
        val start = Button(activity).apply { text = "Start"; isAllCaps = false; tag = SplashStart.BUTTON_TAG }
        root.addView(start, LinearLayout.LayoutParams((240 * dp).toInt(), -2).apply { topMargin = (8 * dp).toInt(); bottomMargin = (40 * dp).toInt() })
        val d = fullScreen(activity, root)
        var opened = 0
        d.show()
        AdLog.note("splash flow: started (the Start button stays disabled until the ad is ready)")
        GamechiefAds.loadSplashBannerAd(banner)
        GamechiefAds.loadSplashAd(activity, root) {
            opened++
            AdLog.note("splash flow: NEXT SCREEN opened ($opened time, must stay 1)")
            d.dismiss()
        }
    }

    /** The intro: your pages, the small native at the bottom with the dots directly above it, full-screen native pages from Firebase. Shows the request counter (must not grow while swiping). */
    fun intro(activity: Activity) {
        val colors = intArrayOf(0xFF3F51B5.toInt(), 0xFF009688.toInt(), 0xFFFF7043.toInt(), 0xFF7E57C2.toInt())
        val pager = IntroPager(activity)
        pager.setPageFactories(colors.mapIndexed { i, c ->
            IntroPager.PageFactory { text(activity, "Intro page ${i + 1}", 24f).apply { setBackgroundColor(c) } }
        })
        val counter = text(activity, "", 11f).apply { setBackgroundColor(0x88000000.toInt()) }
        val root = FrameLayout(activity)
        root.addView(pager, FrameLayout.LayoutParams(-1, -1))
        root.addView(counter, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START))
        root.setOnApplyWindowInsetsListener { _, insets ->
            @Suppress("DEPRECATION")
            (counter.layoutParams as FrameLayout.LayoutParams).topMargin = insets.systemWindowInsetTop
            counter.requestLayout()
            insets
        }
        val d = fullScreen(activity, root)
        pager.setOnFinished { AdLog.note("intro flow: Get started tapped, ad requests=${pager.adRequestCount}"); d.dismiss() }
        val h = Handler(Looper.getMainLooper())
        val tick = object : Runnable {
            override fun run() { counter.text = " ad requests: ${pager.adRequestCount} "; h.postDelayed(this, 500) }
        }
        d.setOnDismissListener { h.removeCallbacks(tick) }
        d.show()
        h.post(tick)
        AdLog.note("intro flow: started, big ad pages from Firebase=${IntroPager.bigAdCount(GamechiefAds.getRemoteBoolean(IntroPager.ENABLE_KEY, false), GamechiefAds.getRemoteLong(IntroPager.REMOTE_KEY, 0))}")
    }

    /**
     * The exit dialog the way an app builds it: the ad is requested NOW (like in onCreate), the dialog opens 3 s later (like a Back press) and must already have its ad.
     * Stay keeps the dialog object: tap Back-like "Show again" to open it again, the ad is still there.
     */
    fun exitDialog(activity: Activity) {
        val dp = activity.resources.displayMetrics.density
        val frame = FrameLayout(activity)
        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((16 * dp).toInt(), (8 * dp).toInt(), (16 * dp).toInt(), 0)
            addView(frame, LinearLayout.LayoutParams(-1, -2))
        }
        AdLog.note("exit dialog flow: ad type=${GamechiefAds.getRemoteString("exitDialogAdType", "banner")}, loadExitDialogAd called now, dialog opens in 3 s")
        val t0 = android.os.SystemClock.elapsedRealtime()
        GamechiefAds.loadExitDialogAd(frame, object : com.gcl.gamechiefads.BannerListener {
            override fun onLoaded() { AdLog.note("exit dialog flow: ad ready after ${android.os.SystemClock.elapsedRealtime() - t0} ms") }
            override fun onFailed(reason: String) { AdLog.note("exit dialog flow: no ad ($reason), the dialog shows without it") }
        })
        val dialogRef = arrayOfNulls<android.app.AlertDialog>(1)
        val d = android.app.AlertDialog.Builder(activity)
            .setTitle(R.string.gads_exit_title).setView(box)
            .setNegativeButton(R.string.gads_exit_stay) { _, _ ->
                // like a second Back press: the SAME dialog object is shown again 1.5 s later and must still hold its ad
                Handler(Looper.getMainLooper()).postDelayed({
                    if (!activity.isFinishing && !activity.isDestroyed) {
                        dialogRef[0]?.show()
                        AdLog.note("exit dialog flow: shown again after Stay, ad box visible=${frame.visibility == View.VISIBLE}, children=${frame.childCount}")
                    }
                }, 1500)
            }
            .setPositiveButton(R.string.gads_exit_exit) { _, _ -> AdLog.note("exit dialog flow: Exit tapped") }
            .create()
        dialogRef[0] = d
        Handler(Looper.getMainLooper()).postDelayed({
            if (!activity.isFinishing && !activity.isDestroyed) {
                d.show()
                d.window?.setLayout((activity.resources.displayMetrics.widthPixels * 0.94).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
                AdLog.note("exit dialog flow: dialog shown, ad box visible=${frame.visibility == View.VISIBLE}, children=${frame.childCount}")
            }
        }, 3000)
    }
}
