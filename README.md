# GamechiefAds

Shared ads library for our Android apps, built on Google's Next-Gen GMA SDK.

## Setup

`settings.gradle` (JitPack, no token needed):

```groovy
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}
```

The app needs `compileSdk 37` (library minSdk is 24).

App `build.gradle` (replace `TAG` with the latest release tag, e.g. `v1.0.7`):

```groovy
dependencies {
    // one dependency: core + ui (native, banner, loader) + Remote Config (Firebase) + mediation (Pangle, Unity, Meta, Mintegral, AppLovin)
    implementation "com.github.gamechiefpk.gamechiefads:gamechiefads:TAG"
}

configurations.all {   // mediation adapters still pull in the old SDK; the two cannot coexist
    exclude group: "com.google.android.gms", module: "play-services-ads"
    exclude group: "com.google.android.gms", module: "play-services-ads-lite"
}
```

Also add these two repositories next to `jitpack.io` (the mediation adapters need them):

```groovy
maven { url = uri("https://artifact.bytedance.com/repository/pangle/") }
maven { url = uri("https://dl-maven-android.mintegral.com/repository/mbridge_android_sdk_oversea") }
```

`AndroidManifest.xml` (inside `<application>`):

```xml
<meta-data android:name="com.google.android.gms.ads.APPLICATION_ID" android:value="ca-app-pub-XXXX~YYYY" />
```

Remote Config (Firebase) is included. It needs the normal Firebase setup once per app: put `google-services.json` in the
`app` folder and add the plugin `com.google.gms.google-services` (project `build.gradle`: `id "com.google.gms.google-services" version "4.6.0" apply false`,
app `build.gradle`: `id "com.google.gms.google-services"`). Without it the app still runs: remote values just use their defaults.

Remove `com.google.android.gms:play-services-ads` from your app. Then see [docs/USAGE.md](docs/USAGE.md).

Recipes for common cases: [docs/USE_CASES.md](docs/USE_CASES.md).
Copy-paste starter (a small complete flow): [docs/starter](docs/starter/README.md).

Migrating an old app with an AI agent: see [adsIntegrationSkills.md](adsIntegrationSkills.md).
