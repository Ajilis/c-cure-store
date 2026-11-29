plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val catalogUrl = providers.gradleProperty("store.catalogUrl").get()
val keystoreFile = providers.environmentVariable("STORE_KEYSTORE_FILE").orNull

android {
    namespace = "io.github.ajilis.ccurestore"
    // Compose 2026.11 exige Android SDK 37.1 (version mineure d'Android 17).
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "io.github.ajilis.ccurestore"
        minSdk = 26
        targetSdk = 36
        versionCode = providers.gradleProperty("store.versionCode").get().toInt()
        versionName = providers.gradleProperty("store.versionName").get()
        buildConfigField("String", "CATALOG_URL", "\"$catalogUrl\"")
    }

    signingConfigs {
        // Clé fixe pour la version de test : sans elle, chaque machine de CI signe avec une
        // clé de debug aléatoire et une version de test ne s'installe pas par-dessus la précédente.
        getByName("debug") {
            storeFile = file("test-debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        if (keystoreFile != null) {
            create("release") {
                storeFile = file(keystoreFile)
                storePassword = providers.environmentVariable("STORE_KEYSTORE_PASSWORD").orNull
                keyAlias = providers.environmentVariable("STORE_KEY_ALIAS").orNull
                keyPassword = providers.environmentVariable("STORE_KEY_PASSWORD").orNull
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keystoreFile != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Pas de bloc de métadonnées de dépendances chiffré par Google dans l'APK
    // (requis pour une éventuelle publication sur F-Droid).
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
}
