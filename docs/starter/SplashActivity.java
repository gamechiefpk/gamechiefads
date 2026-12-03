package com.yourcompany.yourapp;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.gcl.gamechiefads.GamechiefAds;

/**
 * Step 2: the splash. A large banner, a Start button that waits for the ad, one full-screen ad, then the next screen.
 * The layout holds the three tagged views (gads_splash_banner, gads_splash_loading, gads_splash_button): see res/layout/activity_splash.xml.
 */
public class SplashActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        // Open your next screen ONLY inside this Runnable: it runs once, with or without an ad (offline, premium, no fill, time limit).
        // Which ad (app open or interstitial) and double: Firebase splashType / splashDoubleEnable.
        GamechiefAds.loadSplashAd(this, () -> {
            startActivity(new Intent(this, LanguageActivity.class));
            finish();
        });
    }
}
