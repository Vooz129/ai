plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.yarnloop.auto"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.yarnloop.auto"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "0.2.0-vision-alpha"
    }
}
