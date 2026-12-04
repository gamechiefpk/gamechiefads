# The mediation adapters reference optional SDK classes that are not on every app's classpath.
# Without these lines a release build (R8) stops with "Missing classes detected".
-dontwarn com.android.billingclient.api.**
-dontwarn com.android.installreferrer.api.**
-dontwarn com.bytedance.sdk.**
-dontwarn com.unity3d.**
-dontwarn com.applovin.**
-dontwarn com.mbridge.**
-dontwarn com.facebook.ads.**
