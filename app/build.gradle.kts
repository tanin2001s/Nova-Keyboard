plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.tanin.novakeyboard"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.tanin.globalairdefense"
        minSdk = 23
        targetSdk = 35
        versionCode = project.findProperty("buildNumber")?.toString()?.toIntOrNull() ?: 1
        versionName = "1.1.${project.findProperty("buildNumber")?.toString() ?: "0"}"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.webkit:webkit:1.12.1")
    implementation("org.mozilla:rhino:1.7.15")
}