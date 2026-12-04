import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.ksp)
    alias(libs.plugins.google.services)
}

// Release signing comes from an untracked keystore.properties (see keystore.properties.example).
// Without it the release build still works but is signed with the DEBUG key, which Google Play
// rejects: that is only a convenience for local builds, never an upload.
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val hasReleaseKey = keystoreProperties.getProperty("storeFile") != null

android {
    namespace = "com.example.zenith"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.vaibhavpandey.zenith"
        minSdk = 26
        targetSdk = 36
        versionCode = 3
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    sourceSets {
        // Exported Room schemas are used by migration tests
        getByName("androidTest").assets.srcDir("$projectDir/schemas")
        // The real cloud bindings (Firebase sign-in and Firestore) are shared by debug and release.
        // The demo build type uses src/demo instead, so its offline account and invented data
        // can never reach a release build.
        getByName("debug").java.srcDir("src/live/java")
        getByName("release").java.srcDir("src/live/java")
    }

    signingConfigs {
        if (hasReleaseKey) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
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
            signingConfig = signingConfigs.getByName(if (hasReleaseKey) "release" else "debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        // Store screenshots and the demo video only: a fixed offline account with invented
        // history and leaderboard rows. Never uploaded; it writes nothing to Firebase.
        create("demo") {
            initWith(getByName("debug"))
            matchingFallbacks += listOf("debug")
        }
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    kotlinOptions {
        jvmTarget = "11"
    }

    buildFeatures {
        compose = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {

    // ── Core ──────────────────────────────────────────────────────────
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    // ── Jetpack Compose ───────────────────────────────────────────────
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)

    // ── Navigation ────────────────────────────────────────────────────
    implementation(libs.androidx.navigation.compose)

    // ── Lifecycle (ViewModel + StateFlow) ────────────────────────────
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    // ── Room (local database) ─────────────────────────────────────────
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.foundation)
    implementation(libs.litert.support.api)
    implementation(libs.foundation)
    implementation(libs.material3)
    ksp(libs.androidx.room.compiler)

    // ── Hilt (dependency injection) ───────────────────────────────────
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    // ── DataStore (lightweight preferences) ───────────────────────────
    implementation(libs.androidx.datastore.preferences)

    // ── Splash Screen ─────────────────────────────────────────────────
    implementation(libs.androidx.core.splashscreen)

    // ── Debug only ────────────────────────────────────────────────────
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)

    // Firebase — BOM manages all Firebase versions together
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)

    // Google Sign-In via Credential Manager
    implementation(libs.credential.manager)
    implementation(libs.credential.manager.play.services)
    implementation(libs.google.identity)

    implementation("com.google.firebase:firebase-analytics")

    implementation(libs.androidx.media)

    // ── Unit tests ────────────────────────────────────────────────────
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    // ── Instrumented tests (Room migrations, DAOs) ─────────────────────
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}