plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    // Pins the Kotlin compiler that AGP's built-in Kotlin uses.
    alias(libs.plugins.kotlin.android) apply false
}
