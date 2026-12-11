plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    // Not applied: only puts KGP 2.4.21 on the classpath so AGP 9 built-in Kotlin matches the Compose plugin (critic U1).
    alias(libs.plugins.kotlin.android) apply false
}
