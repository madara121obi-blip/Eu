plugins {
    id("com.android.application")
}

android {
    namespace = "com.madara.r75controller"
    compileSdk = 35

    defaultConfig {
        // New package ID avoids the signature conflict with the previously installed APK.
        // Keep this ID unchanged for all future updates of this app.
        applicationId = "com.madara.r75controller.v2"
        minSdk = 23
        targetSdk = 35
        versionCode = providers.gradleProperty("versionCode").orElse("1").get().toInt()
        versionName = "0.2.${providers.gradleProperty("versionCode").orElse("1").get()}"
    }
}
