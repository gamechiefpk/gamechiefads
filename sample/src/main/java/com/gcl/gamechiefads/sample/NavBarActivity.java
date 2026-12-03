package com.gcl.gamechiefads.sample;

import android.app.AlertDialog;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.gcl.gamechiefads.GamechiefAds;
import com.gcl.gamechiefads.ui.AdsActivity;
import com.google.android.material.bottomnavigation.BottomNavigationView;

/**
 * A "home" screen with a bottom bar and the exit dialog, the way a real app does it:
 * - the parent class AdsActivity gives attachNavAds(...): your tab listener runs first, then the library decides if an interstitial is due.
 * - the exit dialog's ad is requested in onCreate (loadExitDialogAd), the dialog is shown on Back.
 */
public class NavBarActivity extends AdsActivity {
    private AlertDialog exitDialog;
    private TextView tab;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        float dp = getResources().getDisplayMetrics().density;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        tab = new TextView(this);
        tab.setTextSize(22);
        tab.setGravity(Gravity.CENTER);
        tab.setText("Home tab. Tap the other tabs: every tap goes through NavAds, the library decides if an ad is due. Press Back for the exit dialog.");
        tab.setPadding((int) (24 * dp), (int) (24 * dp), (int) (24 * dp), (int) (24 * dp));
        root.addView(tab, new LinearLayout.LayoutParams(-1, 0, 1f));

        BottomNavigationView nav = new BottomNavigationView(this);
        nav.inflateMenu(R.menu.sample_nav);
        root.addView(nav, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);

        // ---- bottom bar: ONE call instead of setOnItemSelectedListener (parent class method)
        attachNavAds(nav, item -> {
            tab.setText(item.getTitle() + " tab selected");
            return true;
        });

        // ---- exit dialog: its ad is requested NOW, the dialog opens on Back with the ad already inside
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding((int) (16 * dp), (int) (16 * dp), (int) (16 * dp), (int) (8 * dp));
        TextView title = new TextView(this);
        title.setText("Exit the app?");
        title.setTextSize(18);
        box.addView(title);
        FrameLayout adFrame = new FrameLayout(this);
        box.addView(adFrame, new LinearLayout.LayoutParams(-1, -2));
        GamechiefAds.loadExitDialogAd(adFrame);
        exitDialog = new AlertDialog.Builder(this).setView(box)
                .setNegativeButton("Stay", null)
                .setPositiveButton("Exit", (d, w) -> finish())
                .create();
    }

    @Override
    public void onBackPressed() {
        exitDialog.show();
    }
}
