plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("app.cash.paparazzi")
}

android {
    namespace = "de.healthbuddy.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "de.healthbuddy.app"
        minSdk = 28
        targetSdk = 36
        // Build-Nummer aus GitHub Actions, damit jede APK eine eigene Nummer hat (in den Einstellungen sichtbar)
        versionCode = 100 + (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0)
        versionName = "0.3.0"
        // Nur Pixel (arm64) – spart ca. 30 MB in der APK
        ndk { abiFilters += "arm64-v8a" }
    }

    // Fester Debug-Schlüssel im Repo: so passen alle CI-Builds zueinander und
    // Android installiert Updates einfach drüber (keine Deinstallation, kein Datenverlust).
    signingConfigs {
        getByName("debug") {
            storeFile = file("healthbuddy-debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.09.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.2")

    // Health Connect
    implementation("androidx.health.connect:connect-client:1.1.0")

    // Hintergrund-Prüfung neuer Fotos
    implementation("androidx.work:work-runtime-ktx:2.10.3")

    // KI auf dem Gerät: Gemini Nano (Prompt API) und Bilderkennung für "ist das Essen?"
    implementation("com.google.mlkit:genai-prompt:1.0.0")
    implementation("com.google.mlkit:image-labeling:17.0.9")
    // Barcode-Scanner der Play-Dienste (eigene Kamera-Ansicht, keine Kamera-Berechtigung)
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")

    // AppFunctions: damit Gemini direkt "Essen eintragen" aufrufen kann (Android 16+)
    implementation("androidx.appfunctions:appfunctions:1.0.0")
    ksp("androidx.appfunctions:appfunctions-compiler:1.0.0")

    // Bildschirmfotos der Oberfläche ohne Handy (Paparazzi)
    testImplementation("junit:junit:4.13.2")
    // echtes org.json für JVM-Tests (KI-Test liest die Antworten wie die App)
    testImplementation("org.json:json:20240303")
}

// Paparazzi (Vorschaubilder) braucht für die Tests Java 21
tasks.withType<Test>().configureEach {
    javaLauncher.set(javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(21)) })
}
