// SPDX-License-Identifier: GPL-3.0-or-later

import java.util.Properties

// Kotlin compilation is provided by AGP's built-in Kotlin support,
// so the org.jetbrains.kotlin.android plugin is not applied here.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// The release key is kept offline and never reaches CI (spec §1.2). A
// local keystore.properties (not in git) with storeFile and keyAlias
// signs release builds with it; without the file release builds stay
// unsigned, as F-Droid builds them. The password is not kept on disk: it
// is typed in before each release build and comes in the environment.
// The keystore is PKCS12, one password for the store and the key.
val keystoreFile = rootProject.file("keystore.properties")
val keystorePassword: String? = providers.environmentVariable("CELLPROBE_KEYSTORE_PASSWORD").orNull

android {
    namespace = "org.s0me0ne25.cellprobe"
    compileSdk = 37

    defaultConfig {
        applicationId = "org.s0me0ne25.cellprobe"
        minSdk = 24
        targetSdk = 37
        // versionCode = MAJOR * 10000 + MINOR * 100 + PATCH
        versionCode = 101
        versionName = "0.1.1"
    }

    // Distribution channels. Channel-specific code lives only in flavor
    // source sets (e.g. the self-updater will go to src/github).
    flavorDimensions += "distribution"
    productFlavors {
        create("fdroid") {
            dimension = "distribution"
        }
        create("github") {
            dimension = "distribution"
        }
    }

    if (keystoreFile.exists()) {
        val keystore = Properties().apply { keystoreFile.inputStream().use { load(it) } }
        signingConfigs {
            create("release") {
                storeFile = rootProject.file(keystore.getProperty("storeFile"))
                storePassword = keystorePassword
                keyAlias = keystore.getProperty("keyAlias")
                keyPassword = keystorePassword
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Do not embed the git commit hash: builds from a source
            // tarball must produce the same APK as builds from a clone.
            vcsInfo {
                include = false
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // java.time and other newer JDK APIs on API 24-25
        isCoreLibraryDesugaringEnabled = true
    }

    buildFeatures {
        compose = true
        // BuildConfig.DEBUG: debug-only tools in the settings.
        buildConfig = true
    }

    lint {
        // AGP follows the latest stable Android Studio, not the latest AGP.
        disable += "AndroidGradlePluginVersion"
    }

    testOptions {
        unitTests.all { it.useJUnitPlatform() }
    }

    // The dependency metadata block is encrypted with a Google key and
    // breaks reproducible builds; F-Droid requires it to be absent.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    // Native libraries come prebuilt from the dependencies. AGP strips them
    // only where an NDK is installed, so the APK would differ between a
    // machine with an NDK (F-Droid's buildserver) and one without: keep them
    // as they are everywhere.
    packaging {
        jniLibs {
            keepDebugSymbols += "**/*.so"
        }
    }
}

// The ART baseline profile that AGP merges from the libraries is not
// deterministic (Google issue 231837768): the same commit built elsewhere
// gets a different assets/dexopt/baseline.prof(m), and F-Droid could not
// verify our signed APK (spec §1.2). Without it Android compiles the hot
// code on the phone as before; only the first starts after an install or
// an update are slower.
tasks.matching { it.name.contains("ArtProfile") }.configureEach {
    enabled = false
}

// Without the password AGP would only say "Keystore file not set".
if (keystoreFile.exists() && keystorePassword == null) {
    tasks.matching { it.name.startsWith("validateSigning") && it.name.endsWith("Release") }.configureEach {
        doFirst {
            throw GradleException("Release signing: set CELLPROBE_KEYSTORE_PASSWORD (see README, Releasing)")
        }
    }
}

dependencies {
    implementation(project(":core"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.datastore)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.okhttp)
    implementation(libs.conscrypt.android)
    implementation(libs.brotli.dec)
    implementation(libs.zstd.okio)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    coreLibraryDesugaring(libs.desugar.jdk.libs)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.tls)
    testImplementation(libs.okhttp.mockwebserver)
}
