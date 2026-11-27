import java.util.Properties

plugins {
    // AGP 9 compiles Kotlin itself (built-in Kotlin); only the Compose compiler plugin and KSP are added.
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Spec 6.4: the version comes from the release tag (CI passes -PtmusicVersion=v1.4.2).
// versionCode = major*10000 + minor*100 + patch, mirrored by data/update/Versions.kt.
val tmusicVersion: String =
    (findProperty("tmusicVersion") as String?)?.trim()?.removePrefix("v")?.takeIf { it.isNotEmpty() } ?: "0.0.1"
val tmusicVersionCode: Int = tmusicVersion.substringBefore('-').split('.')
    .map { it.toIntOrNull() ?: 0 }.let { it + listOf(0, 0, 0) }
    .let { (major, minor, patch) -> major * 10_000 + minor * 100 + patch }
    .coerceAtLeast(1)

// Release signing: keystore.properties locally (git-ignored), environment variables on CI.
// The same key must sign every release or Android refuses to update installed copies.
val keystoreProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
fun signingValue(property: String, env: String): String? =
    keystoreProps.getProperty(property)?.takeIf { it.isNotBlank() } ?: System.getenv(env)?.takeIf { it.isNotBlank() }

android {
    namespace = "com.ttttima.tmusic"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.ttttima.tmusic"
        minSdk = 26
        targetSdk = 37
        versionCode = tmusicVersionCode
        versionName = tmusicVersion
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Public repo the self-updater reads releases from. No token is ever embedded.
        buildConfigField("String", "UPDATE_REPO", "\"ttttima/Tmusic\"")
    }

    signingConfigs {
        create("release") {
            val store = signingValue("storeFile", "TMUSIC_KEYSTORE_FILE")
            if (store != null) {
                storeFile = rootProject.file(store)
                storePassword = signingValue("storePassword", "TMUSIC_KEYSTORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "TMUSIC_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "TMUSIC_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
        }
        release {
            isMinifyEnabled = false
            ndk { abiFilters += listOf("arm64-v8a") }
            signingConfig = signingConfigs.getByName("release").takeIf { it.storeFile != null }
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

    // Exported Room schemas double as migration test fixtures.
    sourceSets["androidTest"].assets.directories.add("$projectDir/schemas")

    // youtubedl-android runs Python and ffmpeg from native libs that must exist as real files on
    // disk, so they can't stay compressed inside the APK. Pairs with extractNativeLibs in the manifest.
    packaging {
        jniLibs { useLegacyPackaging = true }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.reorderable)
    // Pinned so the app and kotlinx-coroutines-test in androidTest agree on one coroutines version.
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.youtubedl.library)
    implementation(libs.youtubedl.ffmpeg)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.coil.compose)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)
    implementation(libs.kotlinx.coroutines.guava)
    implementation(libs.haze)
    implementation(libs.haze.blur)

    testImplementation(libs.junit)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}
