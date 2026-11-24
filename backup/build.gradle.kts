plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

/**
 * Google Drive transport: sign-in and file operations. Knows nothing about
 * notes, Room or UI; it moves opaque bytes. All note logic lives in :app.
 */
android {
    namespace = "com.example.securenotes.backup"
    compileSdk = 34

    defaultConfig {
        minSdk = 28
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
    implementation(libs.core.ktx)
    implementation(libs.play.services.auth)
    implementation(libs.coroutines.core)
    implementation(libs.coroutines.play.services)
    implementation(libs.okhttp)

    testImplementation(libs.bundles.test)
}
