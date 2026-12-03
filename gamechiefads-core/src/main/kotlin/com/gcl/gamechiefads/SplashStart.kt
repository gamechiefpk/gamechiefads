package com.gcl.gamechiefads

import android.app.Activity
import android.view.View

/**
 * The Start button of the splash without code: a view tagged [BUTTON_TAG] waits (disabled) until the splash ad is ready, a view tagged
 * [LOADING_TAG] is visible meanwhile, and the ad shows when the button is tapped. No button: the ad shows as soon as it is ready.
 */
object SplashStart {
    const val BUTTON_TAG = "gads_splash_button"
    const val LOADING_TAG = "gads_splash_loading"

    internal fun rootOf(activity: Activity): View = activity.window.decorView

    internal fun bind(activity: Activity, root: View, onNext: Runnable): SplashCallback {
        val button = root.findViewWithTag<View>(BUTTON_TAG)
        val spinner = root.findViewWithTag<View>(LOADING_TAG)
        button?.let { it.isEnabled = false; it.alpha = DISABLED_ALPHA }
        spinner?.visibility = View.VISIBLE
        return SplashCallback { ads ->
            spinner?.visibility = View.GONE
            if (button == null) {
                ads.show(activity, onNext)
            } else {
                button.alpha = 1f
                button.isEnabled = true
                // one tap only: the next screen can never open twice
                button.setOnClickListener { v -> v.isEnabled = false; ads.show(activity, onNext) }
            }
        }
    }

    private const val DISABLED_ALPHA = 0.5f
}
