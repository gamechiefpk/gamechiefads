# Mediation notes per network (migrating an app that already uses adapters)

The single `gamechiefads` dependency already contains the five partner adapters (see the table in [USAGE.md section 10](USAGE.md)).
Mediation itself is configured in the AdMob console; the library only gets the order right (consent, init, then requests).
**Not verified with real adapters yet** (the emulator tests use Google test ids): after migrating, check logcat `[mediation]` and
`[sdk] load ok ... via <network>` lines on a real device.

## Before you start (every network)
1. Remove the old adapter lines from `build.gradle` (`com.google.ads.mediation:*`, the network SDKs) and their maven repositories, the library brings tested Next-Gen versions. Keep only the repositories from the README (pangle, mintegral).
2. Keep the global excludes of `play-services-ads` and `play-services-ads-lite`.
3. Remove old network init code (`AppLovinSdk.initializeSdk`, `UnityAds.initialize`, `AudienceNetworkAds.initialize`, ...). The Next-Gen SDK initialises the adapters itself.
4. Remove old network manifest entries (`AppLovinSdkKey`, network activities and providers). The adapters ship their own.
5. AdMob console: every partner must be in **Privacy & messaging > partner lists**, or it will not serve (GDPR / US states).
6. Turn off auto refresh in each third-party banner unit settings.

## Per network

| Network | Old setup to delete | What changes with the library | Watch out |
|---|---|---|---|
| **Pangle** | `com.pangle.global:ads-sdk`, `PAGSdk.init`, `pangle` maven url, `TTAdSdk` calls | adapter `pangle:8.4.0.5.0` | one ad source mapping per region (US, KR, ROW) in AdMob; consent: call `PangleMediationAdapter.setPAConsent(...)` before init |
| **Unity Ads** | `com.unity3d.ads`, `UnityAds.initialize`, game id in code | adapter `unity:4.21.0.0` | bidding only (waterfall ended 31 Jan 2026): remove old waterfall ad sources in AdMob |
| **Meta Audience Network** | `audience-network-sdk`, `AudienceNetworkAds.initialize`, `AdSettings` test device calls | adapter `facebook:6.22.0.1` | bidding only; needs an Activity for some formats, so always load through the library |
| **Mintegral** | `mbridge` SDK, `MBridgeSDK` init, mintegral maven url | adapter `mintegral:17.1.91.0` | call `MBridgeSDKFactory.getMBridgeSDK().setDoNotTrackStatus(...)` after init if needed |
| **AppLovin** | `com.applovin:applovin-sdk`, `AppLovinSdk.initializeSdk`, `AppLovinSdkKey` meta-data | adapter `applovin:13.6.4.2` | bidding and waterfall, banner only via waterfall; disabled for child-directed / under-age apps |
| **Other (ironSource, Vungle, Chartboost, InMobi, ...)** | all of it | **not in the library**: no tested Next-Gen adapter set | ask the owner: either drop the network or add the adapter in the app and test it |

## How to confirm it works
```
adb logcat -s GamechiefAds
[mediation] AdMobAdapter: READY (310ms); FacebookAdapter: READY (1200ms)
[sdk] load ok: InterstitialAd via Meta Audience Network (640ms) [tried: AdMob Network:err 210ms, Meta Audience Network:ok 640ms]
```
A partner missing from the first line was not initialised: wrong version, missing exclude, or not in the AdMob mediation group.
The debug panel **Health** tab shows fill rate and speed per unit.
