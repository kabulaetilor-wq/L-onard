plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.chaquo.python")
}

// Par défaut l'application est légère : les bibliothèques scientifiques viennent du plugin
// « Python Plus Libs ». Pour les inclure quand même (APK très lourd) : -PheavyLibs=true.
val heavyLibs = (project.findProperty("heavyLibs") as String? ?: "false") == "true"

android {
    namespace = "com.pythonplus"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.pythonplus"
        minSdk = 24
        targetSdk = 34
        versionCode = 5
        versionName = "2.1"
    }

    // Deux éditions : Chaquopy n'embarque qu'une seule version de Python par APK.
    //  py311 : Python 3.11, téléphones 32 bits ET 64 bits (les 32 bits ne gèrent pas Python 3.12 et plus).
    //  py313 : Python 3.13, téléphones 64 bits seulement (bibliothèques plus récentes).
    flavorDimensions += "py"
    productFlavors {
        create("py311") {
            dimension = "py"
            ndk { abiFilters += listOf("armeabi-v7a", "arm64-v8a") }
            buildConfigField("String", "PY_EDITION", "\"3.11\"")
            buildConfigField("String", "PLUGIN_AUTHORITY", "\"com.pythonplus.libs311\"")
            manifestPlaceholders["pluginAuthority"] = "com.pythonplus.libs311"
            manifestPlaceholders["appLabel"] = "Python Plus"
        }
        create("py313") {
            dimension = "py"
            applicationIdSuffix = ".py313"
            versionNameSuffix = "-py313"
            ndk { abiFilters += listOf("arm64-v8a") }
            buildConfigField("String", "PY_EDITION", "\"3.13\"")
            buildConfigField("String", "PLUGIN_AUTHORITY", "\"com.pythonplus.libs313\"")
            manifestPlaceholders["pluginAuthority"] = "com.pythonplus.libs313"
            manifestPlaceholders["appLabel"] = "Python Plus 3.13"
        }
    }

    signingConfigs {
        getByName("debug") {
            storeFile = rootProject.file("debug.keystore")
            storeType = "pkcs12"
            storePassword = "android"
            keyAlias = "pythonplus"
            keyPassword = "android"
        }
    }

    // Les scripts Python (runner, graphismes...) sont aussi copiés dans les assets : le moteur
    // téléchargé les exécute depuis son propre dossier.
    sourceSets.getByName("main").assets.srcDir("src/main/python")

    buildFeatures {
        compose = true
        buildConfig = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

chaquopy {
    defaultConfig {
        pip {
            install("pyflakes")
            if (heavyLibs) {
                install("numpy")
                install("pandas")
                install("matplotlib")
            }
        }
    }
    productFlavors {
        getByName("py311") { version = "3.11" }
        getByName("py313") { version = "3.13" }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.0")
}
