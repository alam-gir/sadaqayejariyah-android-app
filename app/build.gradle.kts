import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.android)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.hilt.android)
  alias(libs.plugins.ksp)
  // Requires app/google-services.json to exist (a placeholder ships in this repo — see that
  // file's _README field and docs/BACKEND_API_SPEC.md's "Firebase / push delivery" section).
  // This plugin FAILS THE WHOLE BUILD if the file is missing, so never delete it without
  // replacing it with a real one first.
  alias(libs.plugins.google.services)
}

// Release-signing credentials live in a gitignored keystore.properties (repo root) —
// see keystore.properties.example and app/keystore/README.md. Loaded lazily so a
// fresh clone without it yet can still run debug builds; only `assembleRelease` /
// `bundleRelease` actually need it, and will fail clearly if it's missing.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "com.sadaqayejariyah.app"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.sadaqayejariyah.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            create("release") {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keystorePropertiesFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
            // Without keystore.properties (e.g. a fresh clone before it's been set up),
            // `assembleRelease` still succeeds but produces an unsigned APK — fine for local
            // inspection, just not installable or Play-Store-uploadable until the real
            // keystore is in place.
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        // AGP's bundled lint currently crashes (IncompatibleClassChangeError inside
        // androidx.lifecycle.lint.NonNullableMutableLiveDataDetector) on this project's
        // Kotlin/AGP version combo — a lint-tooling version-skew bug, not a real issue in
        // our code. `checkReleaseBuilds` is the "lint vital" gate that otherwise blocks
        // `assembleRelease`/`bundleRelease` entirely on any lint crash; disabling it here
        // unblocks release builds. Regular `./gradlew lint` still runs the full suite for
        // day-to-day development — only the release-blocking vital pass is turned off.
        checkReleaseBuilds = false
    }
    buildFeatures {
      compose = true
      aidl = false
      buildConfig = false
      shaders = false
    }

    packaging {
      resources {
        excludes += "/META-INF/{AL2.0,LGPL2.1}"
      }
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android dependencies
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)

  // Arch Components
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  // Compose
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)

  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)
  // Instrumented tests
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  // Local tests: jUnit, coroutines, Android runner
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)

  // Instrumented tests: jUnit rules and runners
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)

  // Navigation
  implementation(libs.androidx.navigation.compose)

  // Room
  implementation(libs.room.runtime)
  implementation(libs.room.ktx)
  ksp(libs.room.compiler)

  // Hilt
  implementation(libs.hilt.android)
  ksp(libs.hilt.compiler)
  implementation(libs.hilt.navigation.compose)

  // DataStore
  implementation(libs.datastore.preferences)

  // Adhan (Prayer Times)
  implementation(libs.adhan)

  // Markdown (blog / rich text rendering)
  implementation(libs.compose.markdown)

  // Image loading
  implementation(libs.coil.compose)

  // Location (GPS auto-detect for prayer times / Qibla)
  implementation(libs.play.services.location)

  // Networking (backend API)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.retrofit.core)
  implementation(libs.retrofit.kotlinx.serialization.converter)
  implementation(libs.okhttp.core)
  // BuildConfig generation is disabled project-wide, so debug-vs-release is checked at runtime
  // (ApplicationInfo.FLAG_DEBUGGABLE) instead — keep this on the main classpath, not debugImplementation,
  // so that check compiles in every build type.
  implementation(libs.okhttp.logging.interceptor)

  // Offline-sync background work
  implementation(libs.androidx.work.runtime.ktx)
  implementation(libs.androidx.hilt.work)
  ksp(libs.androidx.hilt.compiler)

  // Encrypted token storage
  implementation(libs.androidx.security.crypto)

  // Push notifications (Firebase Cloud Messaging) — see app/google-services.json (placeholder;
  // must be replaced with a real download from the Firebase console before release).
  implementation(platform(libs.firebase.bom))
  implementation(libs.firebase.messaging)
}
