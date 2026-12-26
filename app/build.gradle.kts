plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.deskclock.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.deskclock.app"
        minSdk = 16
        targetSdk = 35
        versionCode = 1
        versionName = "0.3.1-api16-spike"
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
}
