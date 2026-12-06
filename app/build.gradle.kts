import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

// Firebase (AI features) is configured by app/google-services.json, downloaded from the Firebase console.
// It is in the repository (or comes from the GOOGLE_SERVICES_JSON secret in CI); without it the app builds and
// runs normally, but promo codes, feedback and push messages don't work. AI stays off unless -Pai.enabled=true.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
    apply(plugin = "com.google.firebase.crashlytics")
}

android {
    namespace = "com.maxility.cards"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.maxility.cards"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        minSdk = 26
        targetSdk = 35
        // Goes up by itself with every CI build (GitHub's run number), so each new APK installs over the last one.
        val build = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0
        versionCode = build + 1
        versionName = "1.0.$build"
        // Shown in the privacy policy / crash reports. Replace with your real support address.
        buildConfigField("String", "SUPPORT_EMAIL", "\"support@maxility.com\"")
        // Shown on the About us / Legal notice pages.
        buildConfigField("String", "COMPANY_NAME", "\"Maxility\"")
        buildConfigField("String", "COMPANY_ADDRESS", "\"United Arab Emirates\"")
        // AI features ship later (launch without AI): off unless built with -Pai.enabled=true, so Firebase
        // settings can be added for push notifications without showing AI.
        // Payments wait for the trade licence: until built with -Ppayments.enabled=true the plan buttons say
        // "Coming soon" and promo codes are the way to unlock a plan.
        buildConfigField("boolean", "PAYMENTS_ENABLED", (project.findProperty("payments.enabled") ?: "false").toString())
        buildConfigField("boolean", "AI_ENABLED", (project.findProperty("ai.enabled") ?: "false").toString())
    }

    // Signing keys live in /signing (not in git). Without them, builds fall back to the debug key.
    val keys = Properties().apply {
        val f = rootProject.file("signing/keystore.properties")
        if (f.exists()) f.inputStream().use { load(it) }
    }
    fun hasKey(prefix: String) = keys.getProperty("$prefix.storeFile")?.let { rootProject.file("signing/$it").exists() } == true
    signingConfigs {
        for (prefix in listOf("personal", "store")) {
            if (!hasKey(prefix)) continue
            create(prefix) {
                storeFile = rootProject.file("signing/" + keys.getProperty("$prefix.storeFile"))
                // CI passes the passwords as environment variables (taken as typed: a properties file would
                // treat a backslash and some other characters in a password as special).
                fun secret(env: String, key: String) = System.getenv(env)?.trimEnd('\r', '\n')?.takeIf { it.isNotEmpty() } ?: keys.getProperty("$prefix.$key")
                storePassword = secret("SIGNING_STORE_PASSWORD", "storePassword")
                keyAlias = secret("SIGNING_KEY_ALIAS", "keyAlias")?.trim()
                keyPassword = secret("SIGNING_KEY_PASSWORD", "keyPassword")
            }
        }
    }

    // Two versions of the app:
    //  - personal: your own copy, unlimited, no payments
    //  - store:    the Google Play version with the free limit and Event Pass / Yearly / Lifetime
    flavorDimensions += "edition"
    productFlavors {
        create("personal") {
            dimension = "edition"
            buildConfigField("boolean", "STORE_EDITION", "false")
            signingConfig = signingConfigs.findByName("personal") ?: signingConfigs.getByName("debug")
        }
        create("store") {
            dimension = "edition"
            buildConfigField("boolean", "STORE_EDITION", "true")
            // Upload key for Google Play (Play App Signing re-signs for users).
            signingConfig = signingConfigs.findByName("store") ?: signingConfigs.getByName("debug")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // Real phones are ARM; dropping x86 emulator libraries halves the APK size.
            ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
        // Gemini Nano (com.google.mlkit:genai-prompt) is built with a newer Kotlin; let this compiler read it.
        freeCompilerArgs += "-Xskip-metadata-version-check"
    }
    // The icon model is memory-mapped, so it must be stored uncompressed.
    androidResources { noCompress += "tflite" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    // Main colours of a logo / photo for My card.
    implementation("androidx.palette:palette-ktx:1.0.0")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    // In-app language picker (per-app language, also on Android 8–12).
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")

    // Camera
    val camerax = "1.4.1"
    implementation("androidx.camera:camera-core:$camerax")
    implementation("androidx.camera:camera-camera2:$camerax")
    implementation("androidx.camera:camera-lifecycle:$camerax")
    implementation("androidx.camera:camera-view:$camerax")

    // On-device ML Kit, models bundled in the APK: no download, works offline, fast.
    implementation("com.google.mlkit:text-recognition:16.0.1")
    // Chinese cards: used only when a card has Chinese writing on it (CardScanner.chineseLines).
    implementation("com.google.mlkit:text-recognition-chinese:16.0.1")
    // Google's document scanner (Settings → Scanning): edges, straightening, shadow removal. Runs in Google Play
    // services, so it adds almost nothing to the app and works on any phone with Play services.
    implementation("com.google.android.gms:play-services-mlkit-document-scanner:16.0.0")
    // Gemini Nano on phones that have it (Android AICore); phones without it skip it (scan/NanoReader.kt).
    implementation("com.google.mlkit:genai-prompt:1.0.0-beta5")
    implementation("com.google.mlkit:barcode-scanning:17.3.0")
    // Latin-letter reading only (owner 5 Dec: Chinese and Arabic readers removed).
    implementation("com.google.android.gms:play-services-base:18.11.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")

    // Local database
    val room = "2.6.1"
    implementation("androidx.room:room-runtime:$room")
    implementation("androidx.room:room-ktx:$room")
    ksp("androidx.room:room-compiler:$room")

    implementation("io.coil-kt:coil-compose:2.7.0")
    // QR code generation for "My card".
    implementation("com.google.zxing:core:3.5.3")
    // Google Play payments (store edition).
    implementation("com.android.billingclient:billing:9.1.0")

    // AI features: sign-in (email link / Google), server calls, App Check (only the real app may call).
    implementation(platform("com.google.firebase:firebase-bom:33.10.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-functions")
    // Owner settings without an update (util/RemoteSettings.kt), usage events (util/Analytics.kt), crash reports.
    implementation("com.google.firebase:firebase-config")
    implementation("com.google.firebase:firebase-analytics")
    implementation("com.google.firebase:firebase-crashlytics")
    implementation("com.google.firebase:firebase-messaging")
    // Promo codes and the feedback form (no sign-in: an anonymous Firebase account per phone).
    implementation("com.google.firebase:firebase-firestore")
    // Firestore swaps the small ListenableFuture library (used by the camera) for full Guava, which it only
    // brings at run time; the same Guava is declared here so the camera code still compiles.
    implementation("com.google.guava:guava:32.1.3-android")
    implementation("com.google.firebase:firebase-appcheck-playintegrity")
    debugImplementation("com.google.firebase:firebase-appcheck-debug")
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")

    // Cloud sync: background uploads (WorkManager) and Google Drive access limited to the app's own files.
    implementation("androidx.work:work-runtime-ktx:2.10.0")

    // Logo / phone-icon reader next to handles and numbers (model in assets/icons.tflite, tools/icon-model).
    implementation("org.tensorflow:tensorflow-lite:2.16.1")
    implementation("com.google.android.gms:play-services-auth:21.3.0")
    // International phone numbers (for WhatsApp links and the default country code).
    implementation("com.googlecode.libphonenumber:libphonenumber:9.0.44")

    testImplementation("junit:junit:4.13.2")
    // Reader accuracy test on made-up cards (androidTest, run by .github/workflows/reader-accuracy.yml).
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    testImplementation("org.json:json:20240303") // real org.json for unit tests (Android's is a stub)
}
