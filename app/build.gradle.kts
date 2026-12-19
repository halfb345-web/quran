plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.jalil.quran"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.jalil.quran"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }

    val keystoreFile = rootProject.file("release.jks")
    val keystorePassword = System.getenv("KEYSTORE_PASSWORD")
    if (keystoreFile.exists() && !keystorePassword.isNullOrEmpty()) {
        signingConfigs.create("fixed") {
            storeFile = keystoreFile
            storePassword = keystorePassword
            keyAlias = System.getenv("KEY_ALIAS") ?: "jalilquran"
            keyPassword = keystorePassword
        }
    }

    buildTypes {
        release {
            // R8 is off so the release build behaves exactly like the tested debug build.
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Signed with the debug key so the APK installs directly (sideload / TV).
            // Replace with your own keystore before publishing to Google Play.
            signingConfig = signingConfigs.findByName("fixed") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    flavorDimensions += "edition"
    productFlavors {
        // Full Quran app (keeps the original applicationId so updates install in place).
        create("full") {
            dimension = "edition"
            buildConfigField("int", "ONLY_SURAH", "0")
        }
        // Separate app: Surat Al-Baqarah only, Sheikh Khalid Al-Jalil.
        create("baqara") {
            dimension = "edition"
            applicationIdSuffix = ".baqara"
            versionNameSuffix = "-baqara"
            buildConfigField("int", "ONLY_SURAH", "2")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions { unitTests.isReturnDefaultValues = true }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // Audio
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-session:1.5.1")

    // Local database
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // Downloads
    implementation("androidx.work:work-runtime-ktx:2.10.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
