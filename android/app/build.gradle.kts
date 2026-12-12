plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// The release APK is signed with the KP Pay key when the build has it
// (GitHub secret KPPAY_KEYSTORE_BASE64), so updates install over older
// versions. Without it, the build falls back to a debug key.
val keystorePath: String? = System.getenv("KPPAY_KEYSTORE")

android {
    namespace = "com.kppay.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.kppay.app"
        minSdk = 26
        targetSdk = 35
        // Each GitHub build gets a higher number, so it installs over the last one.
        val build = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionCode = build
        versionName = "1.0.$build"
    }

    signingConfigs {
        create("kppay") {
            if (keystorePath != null) {
                storeFile = file(keystorePath)
                storePassword = System.getenv("KPPAY_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KPPAY_KEY_ALIAS") ?: "kppay"
                keyPassword = System.getenv("KPPAY_KEY_PASSWORD") ?: System.getenv("KPPAY_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (keystorePath != null) {
                signingConfigs.getByName("kppay")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
}
