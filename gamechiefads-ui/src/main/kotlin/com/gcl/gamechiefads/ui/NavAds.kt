package com.gcl.gamechiefads.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import com.gcl.gamechiefads.GamechiefAds
import com.google.android.material.navigation.NavigationBarView

/**
 * Random interstitial on bottom-navigation taps, one line:
 *
 * ```java
 * NavAds.attach(bottomNav, item -> { showTab(item.getItemId()); return true; });   // instead of bottomNav.setOnItemSelectedListener(...)
 * ```
 *
 * Your listener runs FIRST and decides alone if the tab changes (its result is returned untouched). Only when it accepted the tab, the library gets one
 * `loadRandomInterstitialAd` call: it decides by itself if an ad is due (min gap, every N calls, premium, never two ads at once), so most taps show nothing.
 * Re-tapping the selected tab does not count. Works with BottomNavigationView and NavigationRailView. Needs Material in your app (it has it if it has a bottom bar).
 */
object NavAds {

    @JvmStatic
    fun attach(nav: NavigationBarView, listener: NavigationBarView.OnItemSelectedListener) {
        nav.setOnItemSelectedListener { item ->
            val accepted = listener.onNavigationItemSelected(item)
            if (accepted) activityOf(nav.context)?.let { runCatching { GamechiefAds.loadRandomInterstitialAd(it, null) } }
            accepted
        }
    }

    private fun activityOf(c: Context): Activity? {
        var x: Context? = c
        while (x is ContextWrapper) { if (x is Activity) return x; x = x.baseContext }
        return null
    }
}
