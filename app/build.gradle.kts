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
        versionCode = 104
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

// Sem dependências externas: apenas Kotlin stdlib (implícita) e a plataforma Android.
dependencies {
    testImplementation("junit:junit:4.13.2")
}
