plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "not.really.bevy2"
    compileSdk = 37

    defaultConfig {
        applicationId = "not.really.bevy2"
        minSdk = 24
        targetSdk = 37
        versionCode = 2
        versionName = "0.2.0"

        // Global discovery service (tenant-independent).
        buildConfigField("String", "DISCOVERY_BASE_URL", "\"https://api.bevylabs.com/\"")
        // SSO deep-link scheme. The Bevy backend only emits the token to
        // *whitelisted* schemes via /mobile-app-redirect/<scheme>/ — `bevygeneric`
        // is the one registered for the generic organizer app, so we must use it
        // (an arbitrary scheme like `bevyorganizer` 404s server-side).
        buildConfigField("String", "AUTH_SCHEME", "\"bevygeneric\"")
        manifestPlaceholders["authScheme"] = "bevygeneric"
    }

    // Release signing comes from the environment (set by the release workflow).
    // Without it, assembleRelease produces an unsigned APK.
    val releaseKeystore = System.getenv("BEVY3_KEYSTORE_FILE")
    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = System.getenv("BEVY3_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("BEVY3_KEY_ALIAS")
                keyPassword = System.getenv("BEVY3_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.foundation)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material3.adaptive)
    implementation(libs.androidx.material3.adaptive.layout)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    debugImplementation(libs.androidx.ui.tooling)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.retrofit)
    implementation(libs.retrofit.serialization)
    implementation(platform(libs.okhttp.bom))
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.browser)

    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.mlkit.barcode.scanning)

    implementation(libs.coil.compose)

    testImplementation(libs.junit)
}
