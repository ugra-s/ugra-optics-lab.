plugins { id("com.android.application") }
android {
    namespace = "com.ugra.optics"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.ugra.optics"
        minSdk = 33
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
