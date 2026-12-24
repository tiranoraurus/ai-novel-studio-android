plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
val stableSigningStore = System.getenv("SIGNING_STORE_FILE")
val stableSigningStorePassword = System.getenv("SIGNING_STORE_PASSWORD")
val stableSigningKeyAlias = System.getenv("SIGNING_KEY_ALIAS")
val stableSigningKeyPassword = System.getenv("SIGNING_KEY_PASSWORD")

android {
    namespace = "com.tiranoraurus.ainovelstudio"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.tiranoraurus.ainovelstudio"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "0.2.0"
    }
    signingConfigs {
        if (!stableSigningStore.isNullOrBlank()) {
            create("stable") {
                storeFile = file(stableSigningStore)
                storeType = "PKCS12"
                storePassword = stableSigningStorePassword ?: ""
                keyAlias = stableSigningKeyAlias ?: "ainovelstudio"
                keyPassword = stableSigningKeyPassword ?: ""
            }
        }
    }
    buildTypes {
        getByName("debug") {
            if (!stableSigningStore.isNullOrBlank()) {
                signingConfig = signingConfigs.getByName("stable")
            }
        }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
