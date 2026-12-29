plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.roborazzi)
}

// The release workflow passes the pushed tag, as -PversionName=1.2.3 or
// -PversionName=1.2.3-rc.1, so the artifact carries the version it is released
// under. A build without it keeps the default. versionCode is the 1.2.3 code,
// major * 10000 + minor * 100 + patch, times 100, plus the release candidate
// number, or 99 for the final release. So 2.0.0-rc.1 is 2000001, 2.0.0-rc.2 is
// 2000002 and 2.0.0 is 2000099: every tag counts up from the one before it.
val appVersionName = providers.gradleProperty("versionName").getOrElse("3.1.1")
val versionMatch = requireNotNull(
    Regex("""(\d+)\.(\d+)\.(\d+)(?:-rc\.(\d+))?""").matchEntire(appVersionName),
) {
    "versionName must look like 1.2.3 or 1.2.3-rc.1, not $appVersionName"
}
val (versionMajor, versionMinor, versionPatch) = versionMatch.groupValues.slice(1..3).map(String::toInt)
val releaseCandidate = versionMatch.groupValues[4].toIntOrNull()
require(versionMinor < 100 && versionPatch < 100) {
    "versionName minor and patch must be below 100, not $appVersionName"
}
require(releaseCandidate == null || releaseCandidate in 1..98) {
    "versionName release candidate must be 1 to 98, not $appVersionName"
}

// A release is signed when the keystore and its passwords are in the
// environment. CI decodes the keystore from a repository secret; without the
// four variables a release build stays unsigned, which is what a local build
// does and what the release workflow refuses to publish.
val keystoreFile = providers.environmentVariable("JISHO_KEYSTORE_FILE")
val keystorePassword = providers.environmentVariable("JISHO_KEYSTORE_PASSWORD")
val keyAliasName = providers.environmentVariable("JISHO_KEY_ALIAS")
val keyPasswordValue = providers.environmentVariable("JISHO_KEY_PASSWORD")
val canSignRelease = listOf(keystoreFile, keystorePassword, keyAliasName, keyPasswordValue)
    .all { it.isPresent && it.get().isNotBlank() }

android {
    namespace = "com.elianiva.jisholens"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.elianiva"
        minSdk = 28
        targetSdk = 37
        versionCode = (versionMajor * 10_000 + versionMinor * 100 + versionPatch) * 100 +
            (releaseCandidate ?: 99)
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Blood compiles the core for 64-bit ARM alone, which every supported phone runs.
        ndk { abiFilters += "arm64-v8a" }
    }

    flavorDimensions += "channel"
    productFlavors {
        create("preview") {
            dimension = "channel"
            applicationIdSuffix = ".preview"
            versionNameSuffix = "-preview"
            resValue("string", "app_name", "Jisho Lens Preview")
        }
        create("stable") {
            dimension = "channel"
            resValue("string", "app_name", "Jisho Lens")
        }
    }

    signingConfigs {
        if (canSignRelease) {
            create("release") {
                storeFile = file(keystoreFile.get())
                storePassword = keystorePassword.get()
                keyAlias = keyAliasName.get()
                keyPassword = keyPasswordValue.get()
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
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
        // Each flavor sets app_name with resValue.
        resValues = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    sourceSets.getByName("main") {
        jniLibs.directories += rootProject.file("bindings/build/android").path
        assets.directories += rootProject.file("core/build").path
    }

    packaging {
        // The core calls ONNX Runtime itself, so the APK leaves out its Java layer's library.
        jniLibs.excludes += "**/libonnxruntime4j_jni.so"
        resources.excludes += setOf(
            "/META-INF/{AL2.0,LGPL2.1}",
            "/META-INF/LICENSE*",
            "/META-INF/NOTICE*",
        )
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Screenshot tests render many full-size frames in one JVM.
        unitTests.all { it.maxHeapSize = "896m" }
    }
}

kotlin {
    compilerOptions {
        // The design system builds on Material 3 Expressive, which is still experimental.
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
        )
    }
}

dependencies {
    implementation(project(":bindings"))

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.graphics.shapes)
    debugImplementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.savedstate)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.splashscreen)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.onnxruntime.android)

    testImplementation(libs.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.composable.preview.scanner)
    testImplementation(libs.compose.ui.test.junit4)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
    debugImplementation(libs.compose.ui.test.manifest)
}

tasks.configureEach {
    if (name.startsWith("merge") && name.endsWith("JniLibFolders")) dependsOn(":bindings:androidLibrary")
    // Lint reads the asset directories too.
    if (name.startsWith("merge") && name.endsWith("Assets") || name.contains("lint", ignoreCase = true)) {
        dependsOn(":bindings:tokenizerModel")
    }
}

tasks.withType<Test>().configureEach {
    // Recording writes the screenshots to build/screenshots, which is not a
    // declared task output. A cache hit would skip the render and leave that
    // directory without the new images, so this task always runs.
    outputs.cacheIf("Roborazzi screenshots are not task outputs") { false }
}
