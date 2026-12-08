plugins {
    id("com.android.application")
}

android {
    namespace = "com.madara.r75controller"
    compileSdk = 35

    defaultConfig {
        // Keep this ID unchanged so Android recognizes every build as the same app.
        applicationId = "com.madara.r75controller"
        minSdk = 23
        targetSdk = 35
        versionCode = providers.gradleProperty("versionCode").get().toInt()
        versionName = "0.1.${providers.gradleProperty("versionCode").get()}"
    }
}
