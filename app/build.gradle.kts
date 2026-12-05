plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.neuraproduction.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.neuraproduction.app"
        minSdk = 24
        targetSdk = 34
        versionCode = 23
        versionName = "0.1.22"
    }

    // Signing key comes from the CI environment (GitHub secrets), never from the
    // repository: a published private key would let anyone sign an update this
    // app installs over itself. The same key has to be used for every build, or
    // Android refuses the APK as an update and the phone has to be wiped first.
    val keystorePath = System.getenv("NEURA_KEYSTORE")
        ?: rootProject.file("keystore/neuramove-ci.p12").absolutePath
    signingConfigs {
        create("release") {
            storeFile = file(keystorePath)
            storePassword = System.getenv("NEURA_KEYSTORE_PASS") ?: ""
            keyAlias = System.getenv("NEURA_KEY_ALIAS") ?: "neuramove"
            keyPassword = System.getenv("NEURA_KEY_PASS") ?: ""
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}
