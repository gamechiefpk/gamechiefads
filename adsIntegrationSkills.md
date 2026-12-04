# adsIntegrationSkills

Skill for AI agents (Gemini in Android Studio, Claude Code, Cursor, Copilot...) that add ads to an Android app with **GamechiefAds**.
Read this whole file first, then do the phases **in order**. Java Activities and XML layouts are the target.
Library facts: [README.md](README.md), [docs/USAGE.md](docs/USAGE.md), [docs/starter/](docs/starter/README.md) (copy-paste code), [docs/firebase/](docs/firebase/README.md) (Remote Config).

## Start here (for the AI agent)

The developer pasted the link of this file into the chat of the agent in their **app project** (this library repo is NOT checked out there). Open the app project, then work through this file by yourself, phase by phase, and report at the end.

Every path in this file that starts with `docs/` (or `README.md`) is a file of the library repo. Read or download it from:
`https://raw.githubusercontent.com/gamechiefpk/gamechiefads/main/<path>`  (browser view: `https://github.com/gamechiefpk/gamechiefads/blob/main/<path>`).
Examples: `docs/USAGE.md`, `docs/starter/AppAdsControllerNew.java`, `docs/gamechiefads-check.gradle`, `docs/GamechiefAdsAudit.java`, `docs/GamechiefAdsInit.java`.
To run a script of the library: download it into a scratch folder OUTSIDE the app (for example `curl -L -o <scratch folder>/GamechiefAdsAudit.java <raw url>` (Windows cmd: `%TEMP%`, PowerShell: `$env:TEMP`, bash: `$TMPDIR` or `/tmp`)), then `java <that file> <app folder>`.
**You add every build line yourself; never ask the developer to type or paste a dependency, repository, exclude or plugin line.** Version: read the latest tag from `https://api.github.com/repos/gamechiefpk/gamechiefads/tags` (first entry, like `v1.0.7`); if you cannot reach it, use `v1.0.7`.
**Never skip a question and never skip a screen.** The questions of Phase 1 and Step 0 are mandatory even when you think you can guess the answers. If your chat cannot show a form, ask the same questions as a plain numbered list and wait. Every screen of the app (every `<activity>` of the manifest, and every Fragment or dialog with an ad spot) gets an explicit decision in Phase 4: language screen, intro, home, settings, anything else. At the end the report must contain the **screens table** (Phase 7). A screen that is not in that table means the job is not done.
Do not stop after a phase to ask "should I continue?". Ask the developer only where this file says to ask (the checklist, the removal yes, and the device request). Finish with the Phase 7 report: build green, release check OK, device test passed, every check line below ticked.

```
Phase 1  Audit      find every old ads integration (read only), show the developer what was found
Phase 2  Clean up   remove ALL of it: dependencies, gradle.properties, manifest, old controller classes, layouts, proguard
Phase 3  Set up     the library: repositories, dependency, manifest, the new controller AppAdsControllerNew.java
Phase 4  Screens    splash, language, intro, home (exit dialog, bottom nav), other screens, rewarded, Firebase
Phase 5  Check      build + release check + rules check (no device needed)
Phase 6  Device     ask the developer to attach a phone or open an emulator, install, test everything, verify against this guide
Phase 7  Report     only when everything in Phase 6 passed
```

## Golden rules (never break these)

1. **Ask first (Step 0), code after.** Do not write ad code before the developer has answered the checklist.
2. **Never invent ad unit ids.** Use the ids the developer gives (or confirms from the old code). In debug builds the library uses Google test ads by itself.
3. **Ads never block the user.** Every flow must reach the next screen with or without an ad (offline, premium, no fill, timeout). Open the next screen only inside the library callback, once.
4. **No ad code for things the library does by itself:** automatic random interstitial, app-open on resume, shimmer, hiding an empty ad box, cleanup, premium hiding. Do not re-implement them.
5. **Extra ads (double, full-screen native, big natives) are OFF in code.** They are turned on from Firebase Remote Config. Never hard-code them on.
6. **Timeouts and retry waits are never remote and never written by you.** Do not add your own retry loops, handlers, or delays around ads.
7. **One ads SDK only.** The old ads code is removed completely (Phase 2) before the new code is added. Old and new cannot coexist.
8. Keep ad lines to one line each, under a comment `// ad`. Do not restructure the developer's screens.
9. **Ads that sit inside a dialog are requested when the screen is created, never when the dialog opens** (see the exit dialog). A dialog must show with its ad already loaded.
10. Work on a git branch (`git checkout -b gamechiefads`) and commit after Phase 2 and after Phase 4, so the developer can compare or undo.

---

## Phase 1: audit the old ads integration (read only, change nothing)

Search the whole project (all modules, `settings.gradle`, `gradle.properties`, manifests, `src/main/java`, `res/`, `proguard-rules.pro`, `libs/`) and build a table of what exists. Search for these:

| Where | What to search | Meaning |
|---|---|---|
| `build.gradle` (app + modules) | `play-services-ads`, `play-services-ads-lite`, `firebase-ads`, `com.google.android.ump`, `user-messaging-platform` | old Google ads SDK and the old consent library |
| same | `com.google.ads.mediation`, `com.unity3d.ads`, `applovin`, `audience-network`, `com.facebook.android:audience`, `pangle`, `bytedance`, `mbridge`, `mintegral`, `ironsource`, `vungle`, `chartboost`, `inmobi`, `startapp`, `adcolony`, `pubnative`, `fyber`, `digitalturbine`, `moloco`, `liftoff` | mediation adapters and other ad networks |
| same | `shimmer`, `lottie` (only if used for ad placeholders), `exclude group: 'com.google.android.gms'` | helpers that belong to the old integration |
| `gradle.properties`, `libs.versions.toml`, `ext {}` blocks | version variables or flags of the libraries above, `android.enableJetifier` set only for ads | leftovers |
| `settings.gradle`, root `build.gradle` | `maven { url ... }` of ad networks (pangle, mintegral, unity, applovin, ironsource, vungle, inmobi) | repositories only ad SDKs needed |
| `AndroidManifest.xml` | `com.google.android.gms.ads.APPLICATION_ID`, `AD_MANAGER_APP`, `DELAY_APP_MEASUREMENT_INIT`, `OPTIMIZE_INITIALIZATION`, `OPTIMIZE_AD_LOADING`, `com.google.android.gms.ads.AdActivity`, `AppLovinSdkKey`, `<queries>` blocks for ad apps, any `<meta-data>` or `<activity>`/`<provider>` of an ad network | old declarations (the app id stays, see Phase 3) |
| Java / Kotlin | `MobileAds`, `AdView`, `AdRequest`, `AdLoader`, `InterstitialAd`, `AppOpenAd`, `RewardedAd`, `RewardedInterstitialAd`, `NativeAd`, `NativeAdView`, `UnifiedNativeAd`, `AdListener`, `FullScreenContentCallback`, `UserMessagingPlatform`, `ConsentInformation`, `com.google.android.gms.ads`, `AppLovin`, `IronSource`, `UnityAds` | ad code in screens |
| Java / Kotlin | classes named `*Ad*`, `*Ads*`, `AppOpenManager`, `AdsController`, `AdManager`, `InterstitialManager`, `BannerHelper`, `NativeHelper`, `Consent*`; the `Application` class if it initializes ads; `ProcessLifecycleOwner` used for app-open | the old controller(s) |
| `res/layout`, `res/values`, `res/raw`, `res/anim` | `com.google.android.gms.ads.AdView`, `NativeAdView`, ad `FrameLayout`s with shimmer children, loading dialog layouts, `strings.xml` ad unit ids (`ca-app-pub-...`), shimmer / loading `lottie` json | old ad layouts and ids |
| `proguard-rules.pro`, `consumer-rules.pro` | `-keep class com.google.android.gms.ads.**`, `-dontwarn` for ad networks | old rules |

**Shortcut:** download and run `java GamechiefAdsAudit.java <project folder>` (a JDK is enough, it only reads). It writes `build/gamechiefads-audit.md` (inside the git-ignored `build` folder, so the project stays clean) with this whole table, the old ad unit ids, the screens that show ads (also the ones that reach ads through an old helper class) and **every Activity of the manifest**. Read it, then add what a text search cannot see: ad spots in Fragments, dialogs and adapters, and the exit dialog.

**Screen inventory (mandatory, print it):** one row per screen of the app: name, role (splash / language / intro / home / settings / other), how it shows ads today (banner, native, interstitial on a button, rewarded, none) and the Phase 4 step that will handle it. Read the Activity code of EVERY screen, not only the ones the script flagged.

Print the result to the developer as a table: **file, line, what it is, action (remove / keep / replace)**. Also print the **old ad unit ids** you found (they are the likely answers to Step 0 section A) and every screen that currently shows an ad (they are the places to migrate in Phase 4).
Ask: "Remove all of this and move to GamechiefAds?" and wait for a yes. If nothing old exists, say so and go to Step 0.

## Step 0: ask the developer (show this as a checklist form, wait for the answers)

Render exactly this form, with check boxes, and wait. If the IDE cannot render check boxes, print the list and ask for the numbers. Pre-fill what Phase 1 found ("found in old code: ...") and ask the developer to confirm it.

```
GamechiefAds setup: tick what applies

A. Ad units (paste the ids, or tick "later" to leave placeholders)
 [ ] AdMob app id: ____________________
 [ ] Splash banner (1 id, no floors)
 [ ] Splash app open (floors: high / medium / normal ids)
 [ ] Splash interstitial (floors)        <- needed only if Firebase splashType may be "interstitial"
 [ ] Banner for all screens (floors)
 [ ] Exit dialog banner (1 id)
 [ ] Exit dialog native experiment (1 id)
 [ ] Language screen native (floors)
 [ ] Intro small native (floors)
 [ ] Random interstitial (floors)
 [ ] Rewarded (floors)
 [ ] App open on resume (1 id)
 [ ] I will add the ids later (use placeholders)

B. Extra ads (OFF until Firebase turns them on; tick to declare the unit now)
 [ ] Double splash ad: separate second unit    (blank = same request twice)
 [ ] Double random interstitial: separate second unit (blank = same request twice)
 [ ] Intro full-screen native pages (1 id, no floors)
 [ ] Full-screen native popup (1 id)

C. Screens (Phase 1 pre-filled this from the screen inventory: confirm each line, and ask for the screens the inventory cannot know)
 [ ] The app HAS a language selection screen   [ ] it does NOT
 [ ] The app HAS intro screens                 [ ] it does NOT  -> I will create them (see Step 5)
 [ ] The home screen has a bottom navigation   [ ] it does not
 [ ] The home screen has an exit dialog        [ ] it does not (I will create one)
 [ ] The app has premium / subscriptions       (-> wire GamechiefAds.setPremium)
 [ ] Locked features that can be unlocked by a rewarded ad (list the screens or dialogs)
 [ ] Screens that must NOT get a banner (video player, full-screen media, camera): ____________
 [ ] For EVERY other screen of the inventory (list them here by name): banner [ ] yes  [ ] no  - tick one per screen
 [ ] Old units found in the old code, to map: for each one say what it was used for (splash, language, intro, random click, exit, rewarded, other)

D. Firebase
 [ ] The app already has google-services.json
 [ ] Create the Remote Config values for me (use docs/firebase/remoteconfig.template.json)
```

After the answers, print a one-screen plan (files you will delete, create or change) and continue.

**Shortcut for Phase 3:** save the answers as `gamechiefads-answers.properties` (keys `appId`, `splashBanner`, `splashAppOpen`, `splashInterstitial`, `banner`, `exitBanner`, `exitNative`, `languageNative`, `introNative`, `random`, `rewarded`, `appOpen`, `splashDouble`, `randomDouble`, `introSlideNative`, `fullScreenNative` = ids separated by commas or `later`, and `hasLanguage`, `hasIntro`, `hasPremium` = true/false) and run `java docs/GamechiefAdsInit.java --answers gamechiefads-answers.properties --yes --screens` from the project root (the script is in the library repo `docs/` folder, or download it from raw GitHub). It writes `AppAdsControllerNew.java`, patches the manifest, adds the release check and the unit list `gamechiefads-units.txt`, writes `AGENTS.md`, and prints what is left. It never overwrites a file of the developer.

## Phase 2: clean up (remove every old ad integration)

Make a commit first (`git commit -am "before GamechiefAds"` on a new branch; if the tree is already clean use `git commit --allow-empty -m "before GamechiefAds"`). Then remove, in this order, and compile after each group:

1. **Screens first:** in every Activity / Fragment / Adapter delete the ad code (calls to the old controller, `AdView` creation, `loadAd`, listeners, `onResume` ad code, timers and handlers that wait for ads, consent calls). Keep the rest of the screen exactly as it was: when an ad call also carried a non-ad action (a navigation after an interstitial, an unlock after a rewarded ad), keep the action and note the spot for Phase 4 (for example: `startActivity(...)` stays, the ad wrapper goes; a rewarded unlock becomes a TODO that Phase 4 rewires). Replace the ad spots with the new calls in Phase 4 (note the places now).
2. **Old controller classes:** delete `AppOpenManager`, `AdsController`/`AdManager`/`Consent*`/`*Helper` classes that only exist for ads. If a class also does non-ad work (billing, analytics), keep it and delete only the ad methods.
3. **Layouts and resources:** delete old ad layouts (loading dialogs, native ad templates, shimmer placeholders used only by ads), `AdView` elements (the new ad boxes are plain `FrameLayout`s), unused ad strings and drawables. Keep the ad unit ids in a note for Step 0, then delete the old `strings.xml` entries.
4. **Manifest:** delete the old ad `<meta-data>` entries (`DELAY_APP_MEASUREMENT_INIT`, `OPTIMIZE_*`, network keys), ad `<activity>` / `<provider>` / `<service>` entries of other networks and their `<queries>`. KEEP `com.google.android.gms.ads.APPLICATION_ID` (the library needs it, Phase 3).
5. **Dependencies (`app/build.gradle`, other modules, `libs.versions.toml`):** delete `play-services-ads`, `play-services-ads-lite`, `com.google.android.ump`, every mediation adapter and ad network dependency, ad-only helpers (shimmer/lottie if nothing else uses them; ask the developer about every one you are unsure of: shimmer, lottie, `android.enableJetifier`, `lifecycle-process`, anything that is only used by the old ads classes).
6. **`gradle.properties` and version catalogs:** delete the version variables and flags of the removed libraries (for example `applovinVersion`, `pangleVersion`, `mintegralVersion`, `unityAdsVersion`, `metaMediationVersion`, mediation `*_version` entries). Do not touch unrelated properties (`org.gradle.jvmargs`, `android.useAndroidX`).
7. **Repositories (`settings.gradle`, root `build.gradle`):** delete the ad network `maven { }` lines (they come back in Phase 3 exactly as the README lists them).
8. **ProGuard:** delete the ad `-keep` rules. The library ships its own consumer rules (they also cover the mediation adapters' optional classes). If the later release build (R8) still stops with "Missing classes detected" for an ad network package, add `-dontwarn <that package>.**` and tell the developer.
9. Search again with the Phase 1 table. **Zero hits is the goal.** Hits that stay must be explained to the developer. Build (`./gradlew assembleDebug`): errors that only complain about missing ad classes are the places still to clean.
10. Commit: `git commit -am "remove the old ads integration"`.

## Phase 3: set up the library

### Step 1: repositories, dependency, manifest

Edit the app's build files yourself (`settings.gradle(.kts)` or root `build.gradle` for repositories, the app `build.gradle(.kts)` for the rest; match Groovy or Kotlin DSL and version-catalog style already used), using the exact lines from [README.md](README.md) with `TAG` replaced by the version you resolved above. Add: the JitPack repository, the Pangle and Mintegral repositories, the one `implementation "com.github.gamechiefpk.gamechiefads:gamechiefads:TAG"` line (latest tag; it already contains core, ui, Remote Config and the mediation adapters, so the app lists **no** adapter itself), the global `exclude` of `play-services-ads` and `play-services-ads-lite`, and the Firebase plugin ONLY if the app already has `google-services.json` (without it the plugin stops the build: leave it out and say so in the report).
The library needs **`compileSdk 37`** (and the matching Android SDK platform installed; AGP stops with "requires compile against version 37" otherwise): raise `compileSdk` in the app (and `targetSdk` is the developer's decision, do not change it silently). minSdk must be 24 or higher.
Do **not** put mediation versions into `gradle.properties` anymore: the library carries them. Only a deliberate override (the developer asks for a specific adapter version) goes there.
Manifest: keep (or add) the AdMob app id `<meta-data>` inside `<application>`, and register the controller class: `android:name=".AppAdsControllerNew"` on `<application>`.

### Step 2: `AppAdsControllerNew.java` (all ad units, one place)

Create `AppAdsControllerNew.java` in the app's main package. It is the ONLY place that knows the ad units. Declare only the units the developer gave. A unit ticked "later" is declared with a placeholder id (`ca-app-pub-XXXXXXXXXXXXXXXX/YYYYYYYYYY`): debug builds work (Google test ads), and the release check refuses to ship it until the real id is put in. That is intended, say so in the report.
**Mapping old units to slots:** old splash interstitial -> `splashInterstitialUnits`; old app open -> `splashAppOpenUnits` AND `appOpenUnit`; old banner -> `bannerUnits`; old language/intro natives -> `languageNativeUnits` / `introNativeUnits`; old click interstitial -> `randomInterstitialUnits`; old exit-dialog native -> `exitBannerUnits` only if it was a banner, else `nativeAd("exit_native")`. Ask the developer when one old unit could fit two slots. Firebase `splashType` decides which splash ad runs (default app open): if only an interstitial id exists, tell the developer to set `splashType=interstitial`. Several ids = floors (first id is asked first).

**Variant A (default):** the app has no Application class, or the old one only did ads: `AppAdsControllerNew extends Application` and is the manifest `android:name`.
**Variant B:** the app already has an Application class with other work (Hilt, Firebase, billing): keep it, make `AppAdsControllerNew` a plain class with `static void init(Application app)` containing the same `GamechiefAds.init(...)` code, and call `AppAdsControllerNew.init(this)` from the existing `onCreate()`. Do not register two Application classes.

```java
public class AppAdsControllerNew extends Application {
    @Override public void onCreate() {
        super.onCreate();
        GamechiefAds.init(this, AdsConfig.builder()
                .appId("ca-app-pub-XXXX~YYYY")
                .splashBannerUnit("ID")                                   // large banner, 1 unit
                .splashAppOpenUnits("HIGH", "MEDIUM", "NORMAL")           // floors
                .splashInterstitialUnits("HIGH", "MEDIUM", "NORMAL")      // only if splashType may be "interstitial"
                .splashAppOpenDoubleUnit("SECOND")                        // optional; omit = same request twice
                .appOpenUnit("ID")                                        // app open on resume (automatic)
                .languageNativeUnits("HIGH", "NORMAL")                    // only if a language screen exists
                .introNativeUnits("HIGH", "MEDIUM", "NORMAL")             // small media on every intro slide
                .introSlideNativeUnit("ID")                               // full-screen native between slides (1 unit)
                .bannerUnits("HIGH", "MEDIUM", "NORMAL")
                .defaultBannerType(BannerType.COLLAPSIBLE_BOTTOM)         // every normal screen: collapsible
                .exitBannerUnits("ID")                                    // exit dialog, medium rectangle
                .nativeAd("exit_native").units("ID")                      // exit dialog experiment (medium native)
                .randomInterstitialUnits("HIGH", "MEDIUM", "NORMAL")      // automatic every 3rd new screen + your buttons
                .randomInterstitialDoubleUnit("SECOND")                   // optional
                .rewardedUnits("HIGH", "NORMAL")
                // .autoBanner(true)                                      // optional: a banner on EVERY screen with no XML (Step 7)
                // .maxAdsPerHour(6).maxAdsPerDay(40)                     // optional: limits for the random interstitial
                .build());
    }
}
```

Imports (the snippets above do not repeat them): `com.gcl.gamechiefads.GamechiefAds`, `AdsConfig`, `BannerType`, `RewardListener`, `InterstitialListener` (package `com.gcl.gamechiefads`); `com.gcl.gamechiefads.ui.AdsUi`, `IntroPager`, `NavAds`, `AdsActivity` (package `com.gcl.gamechiefads.ui`).

Premium: where the app learns the purchase state call `GamechiefAds.setPremium(isPremium)` (for PlaySubs: from `onPremiumChanged`). Premium hides every ad.

**Unit list (release safety):** write every real id (app id and units) into `gamechiefads-units.txt` next to `app/build.gradle` (the scaffold does it). The release build then stops when the code contains an id that is not in the list (a typo, or an id of another app).

---

## Phase 4: screens (do the screens the developer has; skip the rest and say so)

### Step 3: splash screen

Flow: large banner, a **Start button that shows a loading indicator until the ad is ready**, then app open or interstitial (chosen by Firebase `splashType`), double controlled by Firebase `splashDoubleEnable`. Do not choose single/double/type in code.

The layout carries three tagged views (any container around them), the library does the rest:
```xml
<FrameLayout android:layout_width="match_parent" android:layout_height="wrap_content"
    android:layout_gravity="bottom" android:tag="gads_splash_banner" />        <!-- large banner, filled by the library -->
<ProgressBar android:layout_width="40dp" android:layout_height="40dp" android:tag="gads_splash_loading" />   <!-- visible while waiting -->
<Button android:layout_width="wrap_content" android:layout_height="wrap_content"
    android:text="Start" android:tag="gads_splash_button" />                   <!-- disabled until the ad is ready (or there is none) -->
```
```java
setContentView(R.layout.activity_splash);
GamechiefAds.loadSplashAd(this, () -> {                          // // ad. The ad shows when Start is tapped; this runs ONCE, with or without an ad
    startActivity(new Intent(this, NextActivity.class));          // language screen if it exists, else intro, else home
    finish();
});
```
That is the whole splash. Without a `gads_splash_button` in the layout the ad shows as soon as it is ready. The button can never stay disabled: the library answers inside its time limit even offline. Next screen order: Language (if exists) -> Intro (compulsory) -> Home. Firebase `splashBannerAd=false` hides the banner.

### Step 4: language screen (only if the app has one)

Add a bottom `FrameLayout`, then one line. The native is small media by default.
```java
AdsUi.loadLanguageNativeAd(findViewById(R.id.nativeFrame));     // // ad: shimmer, hiding on failure, cleanup built in
```
Firebase `langaugeSelectionNativeType` (sic) can change its size. If there is no language screen, skip this step and do not create one.

### Step 5: intro screens (compulsory)

If the app has **no intro screens, ask the developer to add them** (offer to create `IntroActivity` with 3 pages from [docs/starter/](docs/starter/)). Then:

```xml
<com.gcl.gamechiefads.ui.IntroPager android:id="@+id/introPager"
    android:layout_width="match_parent" android:layout_height="match_parent" />
```
```java
IntroPager pager = findViewById(R.id.introPager);
pager.setPages(R.layout.intro_page_1, R.layout.intro_page_2, R.layout.intro_page_3);   // page layouts have NO ad views
pager.setOnFinished(() -> { startActivity(new Intent(this, HomeActivity.class)); finish(); });
```
The pager does all of this by itself: ONE small-media native request shown on every slide (the same ad, hidden while a big page shows), full-screen native pages between the slides when Firebase `introScrBigNativeEnable` is true (count = `noOfBigNativeAdsInIntro`), each requested once and preloaded, close button after 3 s, nothing shown while an ad loads or fails, Get started on the last slide. **Write no other ad code on the intro screens.** If the app already has intro pages (a ViewPager with its own texts and images), move that content into the page layouts you give to `setPages(...)` (same texts, images and colours); never leave the starter placeholder text ("Welcome", "Feature two") in a finished app. Remove the old ad frame and old pager adapter code that is no longer used (and the `viewpager2` dependency if nothing else needs it).

### Step 6: home screen

Banner: the same rule as all screens (Step 7).

**Exit dialog (preloaded).** The library has NO exit dialog of its own: the app owns the dialog, the library only fills one `FrameLayout` in it. The rule: **load the ad in `onCreate`, show the dialog (with the ad already inside) when Back is pressed. Never load the ad when Back is pressed.** Which ad (medium rectangle banner or medium native) is decided remotely by Firebase `exitDialogAdType` (`banner` default, `native`): the code is the same for both.

1. Dialog layout `dialog_exit.xml` (use the developer's own if there is one, otherwise [docs/starter/res/layout/dialog_exit.xml](docs/starter/res/layout/dialog_exit.xml)). It must contain a `FrameLayout` for the ad (give it an id, `wrap_content` height).
2. In `onCreate` of the home screen:
```java
View exitView = LayoutInflater.from(this).inflate(R.layout.dialog_exit, null);
GamechiefAds.loadExitDialogAd(exitView.findViewById(R.id.exitAdFrame));      // // ad: requested NOW, banner or native by Firebase
exitDialog = new AlertDialog.Builder(this).setView(exitView).create();       // keep it in a field
exitView.findViewById(R.id.exitStay).setOnClickListener(v -> exitDialog.dismiss());
exitView.findViewById(R.id.exitExit).setOnClickListener(v -> finish());
```
3. On Back: `exitDialog.show();` (only that). In a `ComponentActivity` use `getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) { public void handleOnBackPressed() { exitDialog.show(); } });`, in a plain `Activity` use `onBackPressed()`.

The ad stays in the dialog when it is closed with Stay and opened again, and is freed with the activity. No ad (premium, no fill, off) = the ad box turns invisible and the dialog is simply smaller. If the developer already has an exit dialog: keep its look, add the `FrameLayout` (`wrap_content` height) and the `loadExitDialogAd` line, and move the old ad loading out of the Back handler into `onCreate` (that is the bug rule 9 forbids). If the old dialog has no Stay / Exit buttons, add them (ids `exitStay`, `exitExit`) and tell the developer.

**Bottom navigation on home:** one line replaces `setOnItemSelectedListener`. Your listener runs first and decides alone if the tab changes; only when it returns true the library gets one random-interstitial call (it decides if it is due: gap, every N calls, premium, never two ads at once).
```java
NavAds.attach(bottomNav, item -> { showTab(item.getItemId()); return true; });   // // ad: instead of bottomNav.setOnItemSelectedListener(...)
```
(If the screen extends `AdsActivity` use `attachNavAds(bottomNav, listener)`. `NavAds` is in the ui module, needs Material in the app, works for `BottomNavigationView` and `NavigationRailView`.)

### Step 7: every other activity

A banner at the bottom, type adaptive collapsible (set once by `.defaultBannerType(COLLAPSIBLE_BOTTOM)` in `AppAdsControllerNew`). Two ways, pick ONE for the whole app:

- **Per screen, no Java:** add to the layout, bottom aligned. The default collapsible banner starts EXPANDED and opens over the screen. Two supported ways: (a) **put the banner frame in a `FrameLayout` on top of the content** (`layout_gravity="bottom"`; with a bottom navigation the FrameLayout is the content area above the bar): the collapsible banner then opens over the content; or (b) keep a `LinearLayout` and use a non-collapsing type in the tag: `android:tag="gads_banner:adaptive"` (the type after the colon wins over the app default). `layout_gravity` does nothing in a `LinearLayout`, and a collapsible banner there pushes your buttons off the screen. `gads_banner_fast` is still collapsible with a collapsible app default. Turn any fixed `dp` height of the old ad box into `wrap_content`:
```xml
<FrameLayout android:layout_width="match_parent" android:layout_height="wrap_content"
    android:layout_gravity="bottom" android:tag="gads_banner" />
```
Use `gads_banner_fast` (no floors, one request; it is still collapsible when the app default is collapsible) on screens the user leaves quickly.
- **Whole app, no XML at all:** `.autoBanner(true)` in `AppAdsControllerNew` (or Firebase `autoBannerEnable`). Every screen gets a banner below its content. Screens the developer named in Step 0 ("must NOT get a banner") go into `.autoBannerExclude("VideoPlayerActivity", ...)`. A screen that already has a banner tag never gets a second one.

The banner hides itself when there is no ad and follows premium. Never put two banners on one screen. Do not add a banner to the splash (it has its own), full-screen media, or video player screens unless the developer asks.

### Step 8: random click interstitial (automatic) and double

- It is **automatic** over every 3rd new screen: write nothing.
- Extra click spots (a button that starts a long action): `GamechiefAds.loadRandomInterstitialAd(this, null);` before the action. If the action must wait for the ad, pass a listener and continue in `onComplete`.
- Double interstitial: do nothing in code; Firebase `doubleInterstitialAdEnable`. Pace: `randomClickAdInterval`, `randomClickTimeGap`, on/off `randomClickInterstitialAd`, automatic part `randomClickAdAutoEnable`.
- Limits for a busy app: Firebase `maxInterstitialsPerHour` and `maxInterstitialsPerDay` (0 = no limit). When a limit is reached the random interstitial is skipped, other ads are not affected.

### Step 9: app open on resume

Automatic from `.appOpenUnit(...)`. Write nothing. Before opening a flow that leaves the app (purchase sheet, share, permission, camera): `GamechiefAds.skipNextAppOpenAd();`.

### Step 10: rewarded ads (locked feature dialogs)

On the dialog button that says "Watch ad to unlock". Give the reward ONLY in `onRewardEarned`:
```java
unlockButton.setOnClickListener(v -> GamechiefAds.loadRewardedAd(this, new RewardListener() {
    @Override public void onRewardEarned(int amount, String type) { unlockFeature(); }      // the only place to unlock
    @Override public void onNotAvailable(String reason) { Toast.makeText(MyActivity.this, "No ad now, try again later", Toast.LENGTH_SHORT).show(); }
}));
```
Premium users get the reward without an ad. Firebase `rewardedAdEnable` can switch it off (then `onNotAvailable("disabled")`): keep your own fallback message.

### Step 11: Firebase Remote Config

Only if the developer ticked D. Put [docs/firebase/remoteconfig.template.json](docs/firebase/remoteconfig.template.json) in the project root (the check task finds it there) and publish it with `firebase deploy --only remoteconfig`; if there is no Firebase project or CLI, leave the file in place and put "publish this file in the Firebase console" in the final report. Check the rules file before it is published: `./gradlew gamechiefAdsValidateRules` (it must print OK). Keys: `splashType`, `splashDoubleEnable`, `splashBannerAd`, `langaugeSelectionNativeType`, `introScrBigNativeEnable`, `noOfBigNativeAdsInIntro`, `interstitialOnPremiumDismiss`, `homescrBannerType`, `bannerAdType`, `autoBannerEnable`, `randomClickInterstitialAd`, `doubleInterstitialAdEnable`, `randomClickAdInterval`, `randomClickTimeGap`, `randomClickAdAutoEnable`, `maxInterstitialsPerHour`, `maxInterstitialsPerDay`, `rewardedAdEnable`, `exitDialogAdType`.
Premium dialog closed without buying: `GamechiefAds.showInterstitialOnPremiumDismiss(this, null);` (shows only when Firebase `interstitialOnPremiumDismiss` is true).
Commit: `git commit -am "GamechiefAds integration"`.

---

## Phase 5: check without a device

1. `./gradlew assembleDebug` compiles with no `play-services-ads` left (`./gradlew :app:dependencies --configuration releaseRuntimeClasspath | grep play-services-ads` prints nothing except `play-services-ads-identifier`, which is allowed).
2. `./gradlew assembleRelease`: it runs `gamechiefAdsCheck` (and the rules check and the unit list check) and must print `gamechiefAdsCheck: OK`. **Exception that is expected:** while the developer still has "later" placeholder ids, or the app id is Google's sample id (`ca-app-pub-3940256099942544~3347511713`), the check stops on exactly those lines. Then the release build is not a failure of your work: list the ids and the app id that must be replaced in the final report. Never remove the check; `-PgamechiefAdsSkipCheck=true` may be used ONCE to prove that the rest of the release build (R8) compiles, and must be mentioned. It stops for a leftover `play-services-ads`, a missing AdMob app id, a placeholder id, or an id that is not in `gamechiefads-units.txt`. Install the check if the app has none: copy `docs/gamechiefads-check.gradle` next to `app/build.gradle` and add `apply from: "gamechiefads-check.gradle"` (Kotlin DSL: `apply(from = "gamechiefads-check.gradle")`).
3. Copy `docs/starter/AGENT_RULES.md` of the library into the app root as `AGENTS.md` (or `GEMINI.md`) so the next agent follows this guide too.
4. Search once more for the Phase 1 table: still zero old hits.
5. `./gradlew :app:gamechiefAdsLayoutLint`: fix every warning (two ad frames in one layout, fixed ad height, banner over content) or tell the developer why one stays.

## Phase 6: test on a device (ask the developer, then test everything)

**Do not skip this phase and do not call the work finished before it passes.**

1. Run `adb devices`. **If several devices are listed** (more than one emulator or phone), ask the developer which one to use and then use only that one (`adb -s <serial> ...`, and `ANDROID_SERIAL=<serial>` for `./gradlew installDebug`). **Never** turn Wi-Fi or mobile data off with `adb shell svc ...` and never kill an emulator: the device may be shared, and it can freeze. Test offline and no fill with the panel's **No fill** condition instead (or ask the developer to switch airplane mode). If no device or emulator is listed, **stop and ask the developer**: "Please connect a phone (USB debugging on) or start an emulator, then tell me." Wait. (Android Studio: Device Manager > start an emulator.)
2. Install and start the debug build: `./gradlew installDebug`, then `adb shell monkey -p <applicationId> -c android.intent.category.LAUNCHER 1`. Read `adb logcat -s GamechiefAds`: the setup check prints in plain words. Fix every `[WARN]` / `[ERROR]`, report every `[INFO]` to the developer. Debug builds use Google test ads automatically.
3. Open the debug panel: shake the phone, or (no shake possible) `adb shell am start -n <applicationId>/com.gcl.gamechiefads.ui.QaActivity` (works from library v1.0.7 on; if the command is refused with "not exported", add a TEMPORARY debug-only trigger such as `view.setOnLongClickListener(v -> { GamechiefAds.showDebugPanel(this); return true; })`, test, and remove it again before the final commit): tabs **Logs, Setup, Config, Health, Test**. On **Test**:
   - **Run all banners and natives** shows only `OK`.
   - **Run the full-screen tour** shows only `OK` for every ad type that is declared.
   - **Splash flow**, **Intro flow**, **Exit dialog flow** walk the flows with one tap (the exit dialog flow must show its ad the moment it opens).
   - If the app has a consent form: **Region: EEA** then **Forget consent and run the form NOW** must show the form, and after answering, ads must still load. Set the region back to **the real one**.
   - Set the condition to **No fill** and then **Slow 8 s**, and run the flows again: nothing may hang, show an empty ad box, or open the next screen twice. Set it back to **Normal**.
4. Walk the REAL app by hand (or with `adb shell input` and screenshots `adb exec-out screencap -p > s.png`), and check each line against this guide:

| # | Check | Expected |
|---|---|---|
| 1 | Splash | large banner, Start disabled with a spinner until the ad is ready, tap Start shows the ad, next screen opens once |
| 2 | Language screen | one small native at the bottom, no empty box on failure |
| 3 | Intro | the same small native at the very bottom (above the navigation bar) with the dots directly above it, on every slide, no extra requests while swiping (debug panel Health tab), Get started works |
| 4 | Home | banner at the bottom, bottom navigation switches tabs normally (an ad now and then, never blocking) |
| 5 | Exit dialog | press Back: the dialog opens with its ad already inside (no loading when it opens); Stay, press Back again: the ad is still there |
| 6 | Other screens | one banner each, none on excluded screens |
| 7 | New screens | an interstitial appears over about every 3rd new screen, with the loading dialog first. Note: for 30 s after the splash app-open ad (and the minimum gap) the log says `DENY_AFTER_APP_OPEN`: that is correct, wait it out or use the panel's **Reset pacing** |
| 8 | Rewarded | the locked dialog's button shows the ad (the first request on a cold emulator can need a few seconds), the reward comes only after it. If it says no ad: wait, tap again after the 60 s pause, and check the Health tab before calling it a failure |
| 9 | Premium | `GamechiefAds.setPremium(true)` (or the panel's Premium toggle): every ad disappears at once |
| 10 | Offline | airplane mode: every screen still works, nothing stuck, no empty ad boxes |
| 11 | Health | the **Health** tab shows requests for each placement; a unit with many misses is marked WEAK: tell the developer |

5. If any line fails: fix it, rebuild, test that line again, and re-run the whole table once at the end. If you cannot see the screen yourself (no screenshot access), ask the developer to tell you what each line shows.
6. Only when **every line passes** go to Phase 7.

## Phase 7: final report to the developer

**The screens table (mandatory):** one row per screen of the Phase 1 inventory: screen, ad placed (banner / native / interstitial / rewarded / none), file and line of the ad call or tag, and the Phase 6 result. Splash, language, intro, home (bottom bar, exit dialog), settings and every other screen must appear; for a screen without ads write why.

List: files created, changed and deleted (the old ads integration that was removed), the ads placed per screen, the Firebase keys to publish, ids that are still placeholders, the Phase 6 table with pass / fail per line, and what you did NOT do (for example "no language screen found, skipped"). Say "integration complete and verified on <device>" only if Phase 6 fully passed.

## Common mistakes to avoid

- Leaving any part of the old integration (a dependency, a manifest entry, a `MobileAds.initialize`, an old controller class) next to the new one.
- Wiring the splash Start button by hand (find the button, disable it, add a listener): use the three tags and `loadSplashAd(this, runnable)`.
- Starting the next activity outside the callback, or twice.
- Calling `loadExitDialogAd` when Back is pressed (it must be requested in `onCreate`, so the dialog opens with its ad), or building the exit dialog without a `FrameLayout` for the ad.
- Calling `loadRandomInterstitialAd` on screen open (the library already does that automatically) or in a loop.
- A banner and the exit banner on the same view, or the same `FrameLayout` used for two ads.
- Reading Firebase values in your own code to choose single/double/banner/native: do not, the library does it.
- Adding your own timers, retries, or "if ad failed try again" code.
- Putting mediation adapter versions in `gradle.properties` or adapter dependencies in the app: the one library line already includes them.
- Declaring the app finished without installing it on a device and walking the table of Phase 6.
