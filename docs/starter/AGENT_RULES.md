# Ads in this app: rules for AI agents

Copy this file into the app's project root as `AGENTS.md` (Claude Code, Codex, Android Studio agent mode) or `GEMINI.md` (Gemini).

This app shows ads with **GamechiefAds** (`com.github.gamechiefpk.gamechiefads:gamechiefads`, Next-Gen Google Mobile Ads SDK). Before you add, change or remove ANY ad code:

1. Read the integration guide: https://github.com/gamechiefpk/gamechiefads/blob/main/adsIntegrationSkills.md
   (copy of the library docs: `docs/USAGE.md`, `docs/USE_CASES.md`). Follow its phases in order: **Phase 1** audit and **Phase 2** remove every old ads integration (dependencies, `gradle.properties`, manifest, old controller classes, layouts), then **Step 0**: show the developer the checklist form and wait for the answers. Never invent an ad unit id. The new controller class is `AppAdsControllerNew.java`.
2. Only the `GamechiefAds` API is used for ads. No `MobileAds.initialize`, no `play-services-ads`, no own timers or retry loops, no ad code in `onResume`.
3. The next screen opens only inside the library callback, once. Banners and splash views use the layout tags (`gads_banner`, `gads_splash_button`, ...).
4. Single or double, app open or interstitial, big native counts: Firebase decides, not the code.
5. The exit dialog is the app's own dialog with one `FrameLayout`; its ad is requested in `onCreate` with `GamechiefAds.loadExitDialogAd(frame)` and the dialog is shown on Back, never load the ad on Back.
6. After the change: run a debug build and read the `GamechiefAds` logcat setup check, open the debug panel (shake) and run **Test > Run all banners and natives**, then `./gradlew assembleRelease` (the `gamechiefAdsCheck` task must print OK).
7. Never say the work is finished before **Phase 6**: ask the developer to attach a device or start an emulator, install the debug build, test every screen against the table of the guide, and only then give the report (**Phase 7**): files changed and deleted, ads per screen, Firebase keys to publish, placeholder ids left, what was skipped.
