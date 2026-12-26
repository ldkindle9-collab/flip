plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.deskclock.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.deskclock.app.legacy"
        minSdk = 16
        targetSdk = 35
        versionCode = 105
        versionName = "1.0.0-legacy"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    kotlinOptions { jvmTarget = "1.8" }

    lint {
        abortOnError = true
        checkReleaseBuilds = false
    }
}

// Conscrypt 2.5.2 (Apache-2.0, minSdk 16): pilha TLS moderna embarcada para
// o Android 4.1, cujas cifras CBC/SHA-1 são recusadas pelos servidores atuais.
dependencies {
    implementation("org.conscrypt:conscrypt-android:2.5.2")
    testImplementation("junit:junit:4.13.2")
}
