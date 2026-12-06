
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// CI can use a persistent private keystore supplied through environment variables.
// Local builds keep using Android's normal debug signing key.
val stableStorePath = System.getenv("DALZZ_KEYSTORE_PATH")
val stableStorePassword = System.getenv("DALZZ_KEYSTORE_PASSWORD")
val stableKeyAlias = System.getenv("DALZZ_KEY_ALIAS")
val stableKeyPassword = System.getenv("DALZZ_KEY_PASSWORD")
val hasStableSigning = listOf(
    stableStorePath,
    stableStorePassword,
    stableKeyAlias,
    stableKeyPassword
).all { !it.isNullOrBlank() }

android {
    namespace = "com.dalzz.ai"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.dalzz.ai"
        minSdk = 23
        targetSdk = 35
        versionCode = 4
        versionName = "1.2.1"
    }

    if (hasStableSigning) {
        signingConfigs {
            create("stable") {
                storeFile = file(stableStorePath!!)
                storePassword = stableStorePassword
                keyAlias = stableKeyAlias
                keyPassword = stableKeyPassword
            }
        }
        buildTypes {
            getByName("debug") {
                signingConfig = signingConfigs.getByName("stable")
            }
        }
    }

    buildFeatures {
        compose = true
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
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui:1.7.6")
    implementation("androidx.compose.ui:ui-tooling-preview:1.7.6")
    implementation("androidx.compose.foundation:foundation:1.7.6")
    implementation("androidx.compose.material3:material3:1.3.1")
    implementation("androidx.compose.runtime:runtime:1.7.6")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    debugImplementation("androidx.compose.ui:ui-tooling:1.7.6")
}

tasks.register("prepareDebugApk") {
    dependsOn("assembleDebug")
    doLast {
        val apk = layout.buildDirectory.file("outputs/apk/debug/app-debug.apk").get().asFile
        val version = android.defaultConfig.versionName
        val renamed = apk.resolveSibling("Dalzz-AI-v${version}.apk")
        check(apk.exists()) { "Debug APK not found: ${apk.absolutePath}" }
        apk.copyTo(renamed, overwrite = true)
    }
}
