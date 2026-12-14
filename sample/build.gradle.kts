// A one-screen app that posts the library's Live Update, for trying it on a phone.
plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "app.tigerduck.liveupdates.sample"
    compileSdk = 37

    defaultConfig {
        applicationId = "app.tigerduck.liveupdates.sample"
        minSdk = 23
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(project(":library"))
}
