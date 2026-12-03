package com.yourcompany.yourapp;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.gcl.gamechiefads.GamechiefAds;
import com.gcl.gamechiefads.RewardListener;

/**
 * Step 5: the home screen.
 * - The banner needs NO code: the FrameLayout in activity_home.xml carries android:tag="gads_banner".
 * - The random interstitial is automatic over every 3rd new screen; the button below is an extra spot.
 * - The exit dialog: its ad is requested ONCE in onCreate (loadExitDialogAd), so it is already there when Back is pressed.
 */
public class HomeActivity extends AppCompatActivity {
    private AlertDialog exitDialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);

        // an extra click spot (the library decides if it is time: gap, every N calls, premium...). null = no listener needed.
        findViewById(R.id.extraButton).setOnClickListener(v -> GamechiefAds.loadRandomInterstitialAd(this, null));

        // ---- exit dialog: build it NOW, request its ad NOW, show it later on Back (never load the ad on Back)
        View exitView = LayoutInflater.from(this).inflate(R.layout.dialog_exit, null);
        GamechiefAds.loadExitDialogAd(exitView.findViewById(R.id.exitAdFrame));     // // ad: banner or native, chosen by Firebase exitDialogAdType
        exitDialog = new AlertDialog.Builder(this).setView(exitView).create();
        exitView.findViewById(R.id.exitStay).setOnClickListener(v -> exitDialog.dismiss());
        exitView.findViewById(R.id.exitExit).setOnClickListener(v -> finish());

        findViewById(R.id.rewardButton).setOnClickListener(v -> GamechiefAds.loadRewardedAd(this, new RewardListener() {
            @Override public void onRewardEarned(int amount, String type) { /* give the reward ONLY here */ }
        }));
    }

    @Override
    public void onBackPressed() {
        exitDialog.show();     // the ad is already inside: showing it again after "Stay" works too
    }
}
