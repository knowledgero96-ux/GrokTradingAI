plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.example.groktradingai"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.groktradingai"
        minSdk = 23
        targetSdk = 35
        versionCode = 20
        versionName = "15.2"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}
