plugins {
    id("com.android.application")
}

android {
    namespace = "com.gcl.gamechiefads.sample"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.gcl.gamechiefads.sample"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    // In your own apps use: implementation("com.gcl:gamechiefads-core:0.1.0")
    implementation(project(":gamechiefads-core"))
    implementation(project(":gamechiefads-ui"))
    implementation("androidx.appcompat:appcompat:1.8.0")
    implementation("com.google.android.material:material:1.12.0")   // the bottom bar demo (NavAds)
    implementation("androidx.recyclerview:recyclerview:1.4.0")   // only for the RecyclerView demo screen
}

// release check of the integration (see docs/gamechiefads-check.gradle): runs before every release build
apply(from = "../docs/gamechiefads-check.gradle")
