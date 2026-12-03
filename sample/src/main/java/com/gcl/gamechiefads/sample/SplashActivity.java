package com.gcl.gamechiefads.sample;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

import com.gcl.gamechiefads.GamechiefAds;

/**
 * The whole splash, as the integration guide wants it: the layout has a banner FrameLayout (tag gads_splash_banner), a ProgressBar
 * (tag gads_splash_loading) and a Start button (tag gads_splash_button). The library fills the banner, keeps the button disabled until the
 * ad is ready, shows the ad on tap and calls the lambda ONCE, with or without an ad. Which ad (app open or interstitial) and double: Firebase.
 */
public class SplashActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);
        GamechiefAds.loadSplashAd(this, () -> {
            startActivity(new Intent(this, MainActivity.class));
            finish();
        });
    }
}
