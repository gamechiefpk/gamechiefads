# GamechiefAds: reference

The quick recipes are in [USE_CASES.md](USE_CASES.md). This page lists everything once, with the exact names.

## 1. The two steps

1. `GamechiefAds.init(application, config)` once, in `Application.onCreate`. The config holds **all your ad units**.
2. In screens call `GamechiefAds.loadXxxAd(...)`. `GamechiefAds` is a static object: use it from any Activity.

Modules: `gamechiefads-core` (all logic, no UI), `gamechiefads-ui` (shimmer, loading dialog, native ads), `gamechiefads-remoteconfig` (Firebase Remote Config),
`gamechiefads-mediation` (the five partner adapters). The one JitPack line pulls all four (see the README).

## 2. Config: where each ad unit goes

"Units" with several ids are **floors**: the first id is requested first (high floor), then the next, then the next.

| Config method | Ad | Floors |
|---|---|---|
| `splashAppOpenUnits(...)` | Splash app open | yes |
| `splashAppOpenDoubleUnit(id)` | 2nd splash app open of a double | no, one unit |
| `splashInterstitialUnits(...)` / `splashInterstitialDoubleUnit(id)` | Splash interstitial (and its double, one unit) | yes / no |
| `splashBannerUnit(id)` | Splash banner, always LARGE_BANNER 320x100 | no, one unit |
| `appOpenUnit(id)` | App open when the user returns (automatic) | no, one unit |
| `bannerUnits(...)` | Banner, all normal screens | yes |
| `exitBannerUnits(...)` | Exit-screen banner (medium rectangle unless `.bannerType(...)`) | yes |
| `randomInterstitialUnits(...)` | Random interstitial: automatic over activity transitions (every 3rd new screen, 30 s gap) and callable on clicks | yes |
| `randomInterstitialDoubleUnit(id)` | 2nd interstitial of a double | no, one unit |
| `introNativeUnits(...)` | Small native, intro screens | yes |
| `fullScreenNativeUnit(id)` | Full-screen native like an interstitial | no, one unit |
| `listNativeUnit(id)` | Native ads inside a RecyclerView (`NativeListAds`) | no, one unit |
| `rewardedUnits(...)` | Rewarded | yes |

Options you can chain after a slot method (they apply to that slot):

```java
.randomInterstitialUnits(HF, MF, NORMAL)
    .minGapSeconds(30)              // at least 30 s since the last ad
    .everyNScreens(3)               // automatic: over every 3rd NEW screen (0 = no automatic ads, buttons only)
    .everyNCalls(3)                 // buttons: only on every 3rd call
    .autoShow(false)                // no automatic ads (buttons only); runtime switch: GamechiefAds.setAutoRandomInterstitialEnabled(boolean)
    .excludeScreens(IntroActivity.class)   // never when called from these screens
    .tierTimeoutMs(3000)            // time for one unit (default 3 s)
    .unitTimeoutMs(HF, 1500)        // give one unit its own time (the high floor rarely fills)
    .skipUnitAfterFails(3, 120)     // 3 misses in a row: skip that unit for 120 s, then try it again
    .disableUnit(MF)                // keep the id, stop requesting it
    .flooring(false)                // no floors: ONE request, to the LAST unit
    .waterfallMode(WaterfallMode.PARALLEL)   // ask all units at once, first ad wins
.bannerUnits(...).bannerType(BannerType.COLLAPSIBLE_BOTTOM)
.rewardedUnits(...).premiumGetsReward(false)
```

Global options: `appId`, `splashTimeoutMs` (default 10 s, the hard limit of a splash), `overallBudgetMs` (default 8 s, the
limit of one whole floors walk), `initTimeoutMs` (in code only: timeouts are never changed from Remote Config), `defaultLoaderText(title, message)`, `testIdsInDebug(false)` (to try your real ids in a debug build; debug
builds otherwise always use Google test ids).

Your own extra spots (optional): `.interstitial(AdPlacement)`, `.rewarded(...)`, `.banner(...)`, `.nativeAd(...)` with
`.units(...)`, called with `GamechiefAds.loadInterstitialAd(activity, placement, listener)` and friends.

## 3. Every method

| Method | What it does |
|---|---|
| `init(app, config)` | Once. |
| `setPremium(boolean)` | Premium: no ads at all. |
| `applyRemoteConfig(json)` | Remote Config overrides (section 5). |
| `setLoadingDialog(ui)` / `setLoadingText(title, message)` | Replace / re-text the loading dialog. |
| `skipNextAppOpenAd()` | Skip the next app-open ad. |
| `loadSplashAppOpenAd(activity, callback)` | Splash. `callback` gets `ads`: call `ads.show(activity, onDone)`. |
| `loadSplashAppOpenAd(activity, double, callback)` | Same, asking for the double in code (Firebase is the master both ways: its `true` or `false` wins over this; the old `loadSplashAppOpenDoubleAd` still works, deprecated). Double is OFF by default: Remote Config `placements.splash.double`. |
| `loadSplashInterstitialAd(activity, callback)` | Same with an interstitial. |
| `loadSplashInterstitialAd(activity, double, callback)` | Same for the interstitial (switch `placements.splash_interstitial.double`). |
| `loadSplashBannerAd(frame[, listener])` | Large banner into a FrameLayout. |
| `loadBannerAd(frame[, isEnableFlooring][, listener])` | Banner, all screens. `isEnableFlooring=false`: one request, to the last unit. |
| `loadExitBannerAd(frame[, isEnableFlooring][, listener])` | Exit banner, same option. |
| `loadCustomBannerAd(frame, unitId, type[, listener])` | Your own unit, size and type. |
| `loadRandomInterstitialAd(activity, listener)` | The random interstitial on YOUR button (the automatic one needs no call). |
| `setAutoRandomInterstitialEnabled(boolean)` / `isAutoRandomInterstitialEnabled()` | Switch the automatic random interstitial on/off at runtime (off: screens are not counted). |
| `loadRandomInterstitialAd(activity, double, listener)` | Same, asking for the double in code (Firebase `placements.random.double` wins over this, true or false; OFF by default). |
| `loadRewardedAd(activity, listener)` | Rewarded. Reward only in `onRewardEarned`. |
| `AdsUi.loadIntroNativeAd(frame[, listener])` | Small native (ui module). |
| `AdsUi.loadFullScreenNativeAd(activity[, listener])` | Full-screen native (ui module). |

All listeners are optional (`null` is fine) and all callbacks run on the main thread. `onComplete` always runs exactly once.

## 4. How a double ad works

Both ads are requested at the same time. The first uses its units with floors; the second is the **same request** as the first (same units), started together, so there is no extra delay; a `...DoubleUnit` is only an optional override (ONE request to that unit). After the first arrives the second is waited for at most a short fixed 1.5 s (never remote), otherwise one ad is shown. Both are shown **at the same time**,
stacked. The user closes the top ad and the other is already underneath, so it feels like the first ad never closed. The
"ad showing" flag is held until the last one closes, and your callback runs once, after the last ad.

## 5. Remote Config (optional)

The library reads Firebase Remote Config by itself (section 11) and applies this JSON from the key `gamechief_ads_config`. You can also call `GamechiefAds.applyRemoteConfig(json)` yourself. The core has no Firebase
dependency. Bad JSON is ignored. It can only change slots you declared, never add new ones.

```json
{"enabled": true,
 "loaderTitle": "Ad is loading", "loaderMessage": "Please wait...",
 "placements": {"random": {"units": ["a","b"], "secondUnit": "c", "everyNCalls": 3, "gap": 30,
                           "enabled": true, "tierTimeoutMs": 3000, "tierTimeouts": {"a": 1500},
                           "flooring": true, "waterfall": "parallel", "disabledUnits": ["b"],
                           "skipAfterFails": 3, "skipForSec": 120, "bannerType": "MEDIUM_RECTANGLE",
                           "premiumGetsReward": true, "loaderTitle": "...", "loaderMessage": "..."}}}
```

Slot names: `splash`, `splash_interstitial`, `splash_banner`, `app_open`, `banner`, `exit_banner`, `random`, `intro_native`,
`fullscreen_native`, `rewarded`. Single or double is chosen by the method you call, so keep your own Remote Config flag:
`loadSplashAppOpenAd(activity, flag, callback)`, or the built-in switch `placements.splash.double`.

## 6. The loading dialog

When an interstitial or rewarded ad has to load at runtime, the "Ad is loading, please wait" dialog is **always** shown
(a default one is built in when the ui module is present). Texts: `setLoadingText`, the config, Remote Config, or per slot
`.loaderText(title, message)`. Look: `GamechiefAds.setLoadingDialog(DefaultLoaderDialog.builder()...build())`
(`title`, `message`, `tips`, `accentColor`, `cardColor`, `textColor`, `cornerRadiusDp`, `dimAmount`, `blurBackground`).

## 7. Guarantees

- Consent (UMP) runs before the SDK starts; denied consent is not asked again for 60 s.
- Fail open: any error means "no ad". Nothing blocks the user: every wait has a timeout.
- Only one full-screen ad flow at a time (a second call is refused, a 5 s watchdog frees the flag if the SDK never answers).
- Premium turned on while an ad loads: the ad is dropped. Ads only show on the visible, alive Activity.
- No random interstitial on back presses.
- Callbacks always come on the main thread, once.

## 8. Migrating an app

1. Remove `play-services-ads`; add the dependency and the excludes from the README. Keep the `APPLICATION_ID` meta-data.
2. Delete your old app-open manager, static ad flags and per-activity counters. Put the ad units in the config (section 2).
3. Splash: `loadSplashAppOpenAd(...)` (or the double / interstitial version). Remove the `CONNECTIVITY_ACTION` receiver:
   a missing network is just "no ad".
4. Replace each old interstitial call with `loadRandomInterstitialAd` (or your own custom spot).
5. Third-party mediation adapters must be the Next-Gen compatible versions (the mediation module has them).

## 9. Debug trace log

Debuggable builds print a trace to logcat, tag `GamechiefAds`, every line prefixed with its area. Release builds
print nothing (and build no log strings).

```
adb logcat -s GamechiefAds
```

Areas: `init`, `gate` (consent, SDK init), `consent`, `sdk` (load ok/failed with the AdMob error code),
`pipeline` and `waterfall` (each unit id, hit or miss, total time), `interstitial`, `random` (the policy decision with
screen count and gap), `appopen`, `splash`, `shower` (ad on screen, closed, watchdog), `pool`, `screen`, `state`
(premium), `banner`, `native`, `banner-ui`, `native-ui`, `loader`, `remote`.

To silence it in a debug build: `GamechiefAds.setDebugLogging(false)`.


## 10. Mediation (AdMob mediation with network adapters)

Supported partners, one tested set in the `gamechiefads-mediation` module (versions from Google's Next-Gen adapter pages):

| Network | Adapter | Notes |
|---|---|---|
| Pangle | `pangle:8.4.0.5.0` | needs the bytedance maven repo. Call `PangleMediationAdapter.setPAConsent(...)` before init if you use consent. One ad source mapping per region (US, KR, ROW) in AdMob. |
| Unity Ads | `unity:4.21.0.0` | bidding only (waterfall support ended 31 Jan 2026). |
| Meta Audience Network | `facebook:6.22.0.1` | bidding only. |
| Mintegral | `mintegral:17.1.91.0` | needs the mintegral maven repo. Call `MBridgeSDKFactory.getMBridgeSDK().setDoNotTrackStatus(...)` after init if needed. |
| AppLovin | `applovin:13.6.4.2` | bidding and waterfall; banner only via waterfall. Disabled for child-directed / under-age apps. |

The single `gamechiefads` dependency already includes it; add the two vendor repositories from the README. Mediation itself needs no library code:
it is set up in the AdMob console and runs inside the ad unit ids you already pass in `AdsConfig`. The library gets the
order right: consent first, then SDK init, and ads are requested only after init completes (Google requires this so
bidding adapters take part in the first request).

What the app must do:

1. Keep the global excludes from the README. Every adapter still depends on the legacy `play-services-ads`, which cannot
   live next to the Next-Gen SDK (duplicate symbols). The module also excludes it per adapter, but other libraries may
   bring it in.
2. Add every mediation partner to the AdMob Privacy & messaging partner lists (GDPR / US states), or the partner will
   not serve.
3. Banners: turn off auto refresh in each third-party network's own ad unit settings.
4. Unity, Meta and Pangle US need an Activity context for some formats: always load through the library (it uses the
   current Activity) rather than calling the SDK yourself.

Check which adapters are really active in a debug build, `adb logcat -s GamechiefAds`:

```
[mediation] AdMobAdapter: READY (310ms); FacebookAdapter: READY (1200ms)
[sdk] load ok: InterstitialAd via Meta Audience Network (640ms) [tried: AdMob Network:err 210ms, Meta Audience Network:ok 640ms]
```

The first line is the adapter status after init, the second shows who served each ad and which sources failed first.
An adapter missing from the first line was not initialised (wrong version, missing exclude, or not in the AdMob group).
Not verified against real adapters yet: the emulator test used Google's test ids only.

Migrating an app that already has adapters? Per-network notes (what to delete, what to watch): [MEDIATION.md](MEDIATION.md).


## 11. Remote Config (built in)

The `gamechiefads-remoteconfig` module (part of the one-line dependency) implements `RemoteConfigSource` with Firebase Remote
Config. The core finds it by name, so the app writes no Firebase Remote Config code. The app needs `google-services.json` and
the google-services plugin once (README). If Firebase is not set up, the library runs without it: getters return your defaults
and fallbacks, and `isRemoteConfigAvailable()` is false.

| What | How |
|---|---|
| Ad rules from the console | Key `gamechief_ads_config` (change: `.remoteConfigKey("key")`, off: `.remoteConfigKey(null)`), JSON of section 5 |
| Add your own value | Config: `.remoteDefault(key, value)` or `.remoteDefaults(map)`; later: `GamechiefAds.addRemoteDefaults(map)` |
| Read a value, anywhere | `GamechiefAds.getRemoteString / getRemoteBoolean / getRemoteLong / getRemoteDouble(key, fallback)` |
| Fetch now | `GamechiefAds.fetchRemoteConfig(listener)` |
| Know when values changed | `GamechiefAds.setRemoteConfigListener(runnable)` (fetch or real-time update) |
| Fetch interval | `.remoteFetchIntervalSeconds(s)`, default 3600 (the server throttles: lower it only while testing) |
| Another backend | `.remoteConfigSource(yourRemoteConfigSource)` |

Value order: the server value, then your default from the config, then the fallback you pass to the getter. Getters never throw
and work before the first fetch (they return the last fetched values of the previous run, or your defaults). Supported
types: String, Boolean, Int, Long, Double. `applyRemoteConfig(json)` from section 3 still exists for manual use.

## 12. No ad available: one pass, a message, no loops

A floors pass requests every unit once (HF, MF, NORMAL) and never repeats. When nothing fills for an ad that loads at runtime
(random interstitial, custom interstitial, rewarded):

1. The loading dialog turns into the message `noAdMessage` (default "No ad available, please try again in a few seconds"; no spinner) and stays `noAdMessageMs` (default 1800 ms), then closes. A custom `AdLoaderUi` that does not implement `showNoAd(...)` gets a toast instead.
2. Then the listener runs (`onNotShown` then `onComplete(false)`; rewarded: `onNotAvailable("no fill")`): the app moves on.
3. That placement is **not requested again** for a fixed 60 s (set in code with `.noFillRetrySeconds`, never remote). A tap inside that time gets the message and
   `onNotShown("no ad available, retry in Ns")` with no requests; a tap after it starts one new pass. A success clears the wait.
4. The app-open prefetch follows the same wait, so returning to the app again and again cannot send repeated requests.

Config: `.noAdMessage(text or null)`, `.noAdMessageMs(ms)`, `.noFillRetrySeconds(seconds)`. Remote Config root key: `noAdMessage`.
Splash and banners are not delayed by this wait: the splash is one pass per launch, a banner is one pass per screen.

## 13. Interstitial and app open: no overlap, quiet time

All full-screen ads share one "ad showing" flag, claimed before loading starts: an interstitial (automatic, button, custom) is refused
while an app-open ad is loading or on screen, and an app-open ad is not shown while an interstitial is loading or on screen
(`DENY_AD_SHOWING`). After an app-open ad (splash or on return) is **closed**, interstitials are refused for
`quietSecondsAfterAppOpen` seconds (default 30, `DENY_AFTER_APP_OPEN`): the automatic random ad skips quietly, a button call gets
`onNotShown` + `onComplete(false)`. The time counts from the close of the app-open ad. Rewarded ads and a splash interstitial are
not affected. Config: `.quietSecondsAfterAppOpen(s)`, Remote Config root key `quietSecondsAfterAppOpen`.

## 14a. Slow connection: the loading dialog stays until the ad is on screen

On a slow connection an ad can be loaded but take a few seconds to appear. The loading dialog (interstitial and rewarded) stays up until
the ad is really on screen, or fails, or the 5 s start watchdog gives up: there is never an empty gap between "dialog gone" and "ad shows".

## 14b. Banners from layout tags, and `AdsActivity`

A FrameLayout with `android:tag="gads_banner"` (also `gads_banner_fast`, `gads_exit_banner`, `gads_exit_banner_fast`,
`gads_splash_banner`) is filled by the library when its screen opens, no code in the activity (`.tagBanners(false)` or
`{"tagBanners": false}` turns it off). `AdsActivity` (ui module) is an optional base screen with short overridable ad methods.
Details and examples: USE_CASES recipes 4b and 4c.

## 14c. QA tools and the setup checker

| Call | What it does |
|---|---|
| `GamechiefAds.checkSetup()` | Returns a list of the usual integration mistakes in plain words, each starting with `[ERROR]`, `[WARN]` or `[INFO]` (empty = all good). Debug builds also print it in logcat (tag `GamechiefAds`) at start. It checks: the AdMob app id in the manifest, the old `play-services-ads` still in the app, Google TEST unit ids in a release build, unit ids that do not look like AdMob ids, slots without units, a double asked without a second unit, a missing ui module, an http rules file. |
| `GamechiefAds.setTestMode(true)` | Every ad request uses Google TEST unit ids, in any build (also release), so testers can click ads without risking your account. Off by default, not remembered across restarts: put it behind your debug or QA menu. |
| `GamechiefAds.openAdInspector()` | Opens Google's Ad Inspector (requests and responses of this device). |
| `GamechiefAds.showDebugPanel(activity)` | **Debug builds only** (does nothing in release): a bottom sheet over the current screen with 4 tabs. **Logs** (live library trace, Copy and Clear), **Setup** (the setup check), **Config** (current rules: units, switches, double, sizes, and a box to apply a rules JSON like Firebase would send) and **Test** (a button for every banner, native, interstitial, double, rewarded, full-screen native and splash ad, plus premium and test mode switches). Call it from a long press or a hidden button. |
| **Shake** | Debug builds only, nothing to call: shaking the phone opens the same panel. Firebase boolean `debugShakeEnabled` (default true) or `.debugShake(false)` turns it off. Release builds register no sensor. |
| `GamechiefAds.openQaScreen(activity)` | **Debug builds only:** the same panel as a full screen for QA. |

**What the Test tab does (debug builds):**

- **Conditions:** Normal, No fill (every request finds no ad, like offline) and Slow 8 s (every request waits 8 s, to see the time limits and the loading dialog). They apply to every ad until you set Normal again. API: `GamechiefAds.setDebugFault(DebugFault.NO_FILL)`; ignored in release builds.
- **Reset pacing:** forgets the gap, the screen and click counters, the quiet time after an app open and the no-fill waits, so the next random interstitial is due now (`GamechiefAds.debugResetPacing()`). The **Config** tab shows this state live (updates every second): premium, ad showing, last ad, counters, waits.
- **Whole flows in one tap:** the splash (large banner, Start button with the `gads_splash_*` tags, ad, next screen once), the intro (your pages, small native, full-screen ad pages from Firebase, a request counter that must not grow while swiping) and the exit dialog (its ad is requested first and the dialog opens 3 s later, like onCreate then Back: it must already show its ad; banner, or a medium native when Firebase `exitDialogAdType` is `native`).
- **Health tab:** per placement and per ad unit: requests, how many were filled, the average load time and the last time; a unit with 5+ requests and under 30% fill is marked WEAK (move it down the floors or replace it). The numbers live in memory for this session only, nothing is sent anywhere (`GamechiefAds.debugHealth()`).
- **Run all banners and natives:** loads each one in turn and lists `OK` / `FAIL`, the time it took and the reason. **Run the full-screen tour:** random interstitial, rewarded, full-screen native and splash ad one after the other (you close each ad), with the same result list. Every button of the Test tab also writes its result into that list.

**Test consent (GDPR) without travelling:** debug panel (or QA screen) > **Test** > *Consent*. **Region: EEA** makes the next consent run act as if the phone is in the EU (this device is registered as a UMP test device for you), **Forget consent and run the form NOW** shows the real form, **Region: the real one** puts it back, **Show consent status** prints the state. The result appears in the **Logs** tab. In code (debug builds only): `GamechiefAds.setDebugConsent(DebugConsent.EEA)`, `debugRunConsent(activity)`, `debugConsentStatus(activity)`.

## 14d. Splash without code, release check, agent rules

- **Splash:** tag a Start button `gads_splash_button`, a ProgressBar `gads_splash_loading` and the banner container `gads_splash_banner`, then `GamechiefAds.loadSplashAd(this, () -> startActivity(...))`. The button is disabled until the ad is ready (or there is none), the ad shows on tap, your code runs once. Without a tagged button the ad shows as soon as it is ready. Inside a Fragment or dialog: `loadSplashAd(activity, rootView, runnable)`.
- **Release check:** copy [gamechiefads-check.gradle](gamechiefads-check.gradle) next to your app `build.gradle` and add `apply from: "gamechiefads-check.gradle"` (Kotlin DSL: `apply(from = "gamechiefads-check.gradle")`). `./gradlew :app:gamechiefAdsCheck` runs by itself before every release build and stops it for: the old `play-services-ads` in the release app, no `APPLICATION_ID` meta-data in the manifest, Google's sample app id in the manifest, a placeholder ad id (`XXXX`, `YOUR_...`). The **unit list**: when a file `gamechiefads-units.txt` is next to `build.gradle` (one AdMob id per line, `#` comments), every real id found in the sources must be in it, so a typo or an id of another app can never ship (listed but unused = warning; `-PgamechiefAdsRequireUnitList=true` makes a missing file an error). Google TEST unit ids in `src/main` are a warning (fine behind a `BuildConfig.DEBUG` switch); `-PgamechiefAdsStrict=true` turns warnings into errors, `-PgamechiefAdsSkipCheck=true` skips it once.
- **Layout lint:** `./gradlew :app:gamechiefAdsLayoutLint` (also part of `gamechiefAdsCheck`) reads `res/layout*/*.xml` and warns about: two ad frames (`gads_*` tags) in one layout, an ad frame with a fixed `dp` height (use `wrap_content`), and a banner pinned to the top/bottom of a `FrameLayout`/`RelativeLayout` that also holds other views (it may cover a button: policy risk). `-PgamechiefAdsStrict=true` turns the warnings into errors.
- **Audit an OLD app before you migrate:** `java docs/GamechiefAdsAudit.java /path/to/app` (JDK only, read only) writes `gamechiefads-audit.md`: a table of file, line, what it is and the action (remove / replace / keep) for old ads dependencies, manifest entries, ad code, ad layouts and proguard rules, plus the old ad unit ids and the screens that show ads.
- **CI:** copy [ci/gamechiefads-ci.yml](ci/gamechiefads-ci.yml) to `.github/workflows/` of your app: every pull request compiles, runs the tests and the strict ads check (the same task as the release build).
- **Agent rules:** copy [starter/AGENT_RULES.md](starter/AGENT_RULES.md) into your app as `AGENTS.md` or `GEMINI.md`, so Gemini in Android Studio, Claude Code or Codex read the integration guide ([adsIntegrationSkills.md](../adsIntegrationSkills.md)) before they touch ads.

- **Exit dialog:** see section 14e (the library has no dialog of its own: you keep your dialog, one `FrameLayout` in it gets the ad, requested in `onCreate`).
- **Check the rules JSON before you publish it:** `./gradlew :app:gamechiefAdsValidateRules` (same script as the release check) reads every `gamechief_ads_config*.json` and the `gamechief_ads_config` parameter of a `remoteconfig.template.json`, or `-PrulesFile=path.json`. The app ignores a wrong key quietly; the task reports a typo (`everyNCall` -> "Did you mean everyNCalls?"), a text instead of a boolean or number, a wrong banner type, an unknown slot name. In code: `GamechiefAds.validateRules(json)`; the debug panel's **Apply rules JSON** shows the same result. It runs inside `gamechiefAdsCheck` too.
- **Scaffold for a new app:** from your project root run `java docs/GamechiefAdsInit.java` (a JDK is enough, nothing to install). It asks the checklist questions (or `--answers gamechiefads-answers.properties --yes`), then writes `AppAdsControllerNew.java` with only the units you gave (`later` = placeholder ids that the release check refuses to ship), adds `android:name` and the AdMob app id to the manifest, copies the release check and adds its apply line, and writes `AGENTS.md`. `--screens` also copies the starter splash, language and intro screens. It never overwrites a file of yours and only prints the dependency lines (build files differ too much to edit blindly).

## 14e. The easy way: exit dialog, bottom navigation, automatic banner, limits

Each recipe is a few lines. None of them needs a decision about single/double or banner/native in code: Firebase decides.

### Exit dialog with its ad (preloaded)

The library has **no exit dialog**. You keep (or build) your own dialog; the library only fills one `FrameLayout` in it. One rule: **request the ad in `onCreate`, show the dialog on Back.** The dialog then opens with its ad already inside, and it never loads anything while the user waits.

1. Your dialog layout needs a `FrameLayout` for the ad ([starter/res/layout/dialog_exit.xml](starter/res/layout/dialog_exit.xml) is a ready one):
```xml
<FrameLayout android:id="@+id/exitAdFrame" android:layout_width="match_parent" android:layout_height="wrap_content" />
```
2. `onCreate` of the home screen (build the dialog, request the ad, keep the dialog in a field):
```java
View exitView = LayoutInflater.from(this).inflate(R.layout.dialog_exit, null);
GamechiefAds.loadExitDialogAd(exitView.findViewById(R.id.exitAdFrame));   // the ad is requested NOW
exitDialog = new AlertDialog.Builder(this).setView(exitView).create();
```
3. Back: `exitDialog.show();` (nothing else). Stay then Back again shows the same ad again.

Which ad? Firebase `exitDialogAdType`: `banner` (default, a medium rectangle from `exitBannerUnits(...)`) or `native` (a medium native from `.nativeAd("exit_native").units(...)`, it borrows other native units when it has none). Change it any time in Firebase: no app update. No ad (premium, no fill, ads off) = the ad box disappears and the dialog is just smaller. The ad is freed when the activity is destroyed. Looking at it with the debug panel: Test tab > **Exit dialog flow**.

### Bottom navigation: `NavAds`

Instead of `bottomNav.setOnItemSelectedListener(...)` write the same listener inside `NavAds.attach`:
```java
NavAds.attach(bottomNav, item -> { showTab(item.getItemId()); return true; });
```
Your listener runs first and alone decides if the tab changes (its answer is returned untouched, so navigation can never be disturbed). Only when it said yes, the library gets one `loadRandomInterstitialAd` call, which decides if an ad is due (min gap, every N calls, premium, never two ads at once). Most taps show nothing. Needs the Material library (an app with a bottom bar has it).

If the screen extends `AdsActivity` (ui module) call the shorter `attachNavAds(bottomNav, listener)` instead; it does the same. The sample app has a working bottom-bar screen: `NavBarActivity` (open it from the sample main screen, it also shows the preloaded exit dialog ad).

### A banner on every screen with no XML: `autoBanner`

```java
AdsConfig.builder() ... .autoBanner(true).autoBannerExclude("VideoPlayerActivity", "CameraActivity") ...
```
or Firebase `autoBannerEnable` = true (JSON: `"autoBanner": true`, `"autoBannerExclude": [...]`). When a screen comes to the front, its content is moved into a vertical layout with the banner **below** it, so the banner never covers a button. It uses the normal banner slot (floors, type, premium hiding, shimmer). It skips: excluded screens (simple or full class name), screens that already have a banner tag, and screens of libraries (Google, AndroidX). Off by default.

### Limits for a busy app

```java
.maxAdsPerHour(6).maxAdsPerDay(40)           // in the config, or Firebase maxInterstitialsPerHour / maxInterstitialsPerDay
```
Counts every full-screen ad shown (also splash and app open) in the last hour and the last 24 hours (kept across restarts). At the limit the **random interstitial** is skipped (automatic and button), other ads are not affected. `0` = no limit (default). The Config tab of the debug panel shows `ads per hour/day shown` live.

### Safety net: the unit list

Put every AdMob id of the app in `gamechiefads-units.txt` next to `app/build.gradle`. `./gradlew assembleRelease` then stops when the code uses an id that is not in the list. See 14d.

A copy-paste starter with a complete small flow is in [starter/](starter/README.md). The sample app has a "QA tools" screen.

## 14. Changing behaviour for every app without a release

Library code cannot be updated inside an app that is already released (Google Play forbids downloading code). Behaviour can: every
setting is remote. Layers, lowest first: your config in code, the **shared rules file** (`.remoteConfigUrl("https://...")`, one
https JSON for all your apps, fetched hourly, last good copy kept on the device), Firebase Remote Config (key
`gamechief_ads_config`), and `GamechiefAds.applyRemoteConfig(json)`. A later layer overrides an earlier one only for the keys it
contains; `{"enabled": false}` anywhere is a kill switch that later layers that do not mention it cannot undo. Any failure (offline,
bad JSON, wrong address) keeps the last good rules. The JSON keys are in USE_CASES recipe 21 and the example file
`docs/ads_rules.example.json`. New library features should ship behind a setting whose default is the old behaviour.
