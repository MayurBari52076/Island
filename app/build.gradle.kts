plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "dev.mayur.island"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig {
        applicationId = "dev.mayur.island"
        minSdk = 36; targetSdk = 37
        versionCode = 2; versionName = "0.2"
    }
    val ks = System.getenv("KEYSTORE_FILE")
    if (ks != null) signingConfigs.getByName("debug") {
        storeFile = file(ks); storeType = "PKCS12"
        storePassword = System.getenv("KEYSTORE_PASSWORD")
        keyPassword = System.getenv("KEYSTORE_PASSWORD")
        keyAlias = "island"
    }
    buildFeatures { compose = true }
}
dependencies {
    implementation("androidx.dynamicanimation:dynamicanimation:1.0.0")
    testImplementation("junit:junit:4.13.2")
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.datastore:datastore-preferences:1.1.7")
}
