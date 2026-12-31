plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
 namespace = "com.tanin.dualaudioroom"
 compileSdk = 35
 defaultConfig {
  applicationId = "com.tanin.dualaudioroom"
  minSdk = 23
  targetSdk = 32
  versionCode = 1
  versionName = "1.0"
 }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget = "17" }
}
