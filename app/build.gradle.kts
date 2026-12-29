plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.tanin.novakeyboard"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.tanin.novakeyboard"
        minSdk = 23
        targetSdk = 35
        versionCode = 10
        versionName = "1.9"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("org.mozilla:rhino:1.7.15")
}
