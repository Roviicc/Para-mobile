plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "ph.para.app"
    compileSdk {
        version =
            release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
    }

    defaultConfig {
        // Provisional: final only at the first upload to Google Play, after which it can't change.
        applicationId = "ph.para.app"
        // Provisional: the owner has not chosen the oldest Android version yet.
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "0.1.0"

        // Where a debug build sends the usage counts to try them: README.md. No release reads it.
        val tryCountsAt = providers.gradleProperty("tryCountsAt").getOrElse("")
        buildConfigField("String", "TRY_COUNTS_AT", "\"$tryCountsAt\"")
    }

    buildFeatures {
        compose = true
        // The app's version, for the usage counts.
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // Robolectric draws the app's own screens in a plain test, and so needs its strings and pictures.
    testOptions.unitTests.isIncludeAndroidResources = true

    lint {
        warningsAsErrors = true
        // A new release of a library must not turn an unrelated pull request red.
        disable += listOf("AndroidGradlePluginVersion", "GradleDependency", "NewerVersionAvailable")
        // The icon is the owner's to design. It comes with the app shell.
        disable += "MissingApplicationIcon"
        // MapLibre brings Timber along, and its lint rule with it. The app logs with Android's Log.
        disable += "LogNotTimber"
        // The vehicles are the owner's drawings, path for path. Thinning them would redraw them.
        disable += "VectorPath"
    }
}

dependencies {
    implementation(projects.shared)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.work.runtime)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.ktor3)
    implementation(libs.coil.svg)
    implementation(libs.koin.androidx.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.maplibre.android)
    implementation(libs.okhttp)

    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.kotlin.test.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.ktor.client.mock)
    testImplementation(libs.robolectric)
}

tasks.withType<Test>().configureEach {
    // Robolectric stands in for Android's own part of Java, which Java 21 keeps closed.
    jvmArgs(
        "--add-opens=java.base/jdk.internal.access=ALL-UNNAMED",
        "--add-opens=java.base/java.io=ALL-UNNAMED",
    )
    // ShippedFaresTest reads both copies of the fares as files.
    inputs
        .files(
            "src/main/assets/published/fares.v1.json",
            rootProject.file("parity-fixtures/fare-file-published.json"),
        ).withPropertyName("fares")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}
