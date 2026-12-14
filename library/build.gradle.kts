plugins {
    alias(libs.plugins.android.library)
    `maven-publish`
}

android {
    namespace = "app.tigerduck.liveupdates"
    compileSdk = 37

    defaultConfig {
        // Below Android 16 a Live Update is an ordinary ongoing notification, which every
        // version down to this one posts.
        minSdk = 23
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    publishing {
        singleVariant("release") {
            withSourcesJar()
        }
    }
}

kotlin {
    explicitApi()
}

dependencies {
    // NotificationCompat's promoted-ongoing, short critical text and ProgressStyle.
    api(libs.androidx.core)
    testImplementation(libs.junit)
    // The notification as posted, and NotificationManager, on the JVM.
    testImplementation(libs.robolectric)
}

// JitPack builds a tag with -Pgroup and -Pversion, giving com.github.tigerduck-app:live-updates-compat:<tag>.
afterEvaluate {
    publishing {
        publications {
            register<MavenPublication>("release") {
                from(components["release"])
                val passed = gradle.startParameter.projectProperties
                groupId = passed["group"] ?: "com.github.tigerduck-app"
                artifactId = "live-updates-compat"
                version = passed["version"] ?: "0.0.0-SNAPSHOT"
            }
        }
    }
}
