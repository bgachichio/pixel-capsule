plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "org.gachichio.capsule"
    compileSdk = 37 // Android 17 APIs (Notification.MetricStyle) behind SDK_INT checks; target stays 36

    defaultConfig {
        applicationId = "org.gachichio.capsule"
        minSdk = 31          // Android 12: TYPE_ACCESSIBILITY_OVERLAY cutout mode, notification categories
        targetSdk = 36       // raise to 37 once platform 37 is installed (DEPLOY.md)
        versionCode = 1
        versionName = "1.0.0"
    }

    // Signing comes only from the environment (CI secrets, or a local shell). Never from a file in git.
    signingConfigs {
        create("release") {
            val ks = System.getenv("CAPSULE_KEYSTORE")
            if (ks != null) {
                storeFile = file(ks)
                storePassword = System.getenv("CAPSULE_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("CAPSULE_KEY_ALIAS")
                keyPassword = System.getenv("CAPSULE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (System.getenv("CAPSULE_KEYSTORE") != null) signingConfigs.getByName("release") else null
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true; buildConfig = true }
    lint {
        abortOnError = true
        warningsAsErrors = false
        checkReleaseBuilds = true
    }
    testOptions { unitTests.isReturnDefaultValues = true }
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons) // four tab icons; R8 strips the rest
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.savedstate)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
