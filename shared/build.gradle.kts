import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest

plugins {
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.android.lint)
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

lint {
    warningsAsErrors = true
    // A new release of a library must not turn an unrelated pull request red.
    disable += listOf("AndroidGradlePluginVersion", "GradleDependency", "NewerVersionAvailable")
}

kotlin {
    explicitApi()

    android {
        namespace = "ph.para.shared"
        compileSdk {
            version =
                release(libs.versions.android.compileSdk.get().toInt()) {
                    minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
                }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()

        // Runs commonTest on the JVM against the Android build of the core.
        withHostTest {}
    }

    // The same tests on a plain JVM, which proves the core needs nothing from Android.
    jvm()

    // For the iPhone app, which comes after Android. Nothing builds them yet.
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            // Each app gives its own client, and collects the map as a Flow.
            api(libs.kotlinx.coroutines.core)
            api(libs.ktor.client.core)
            // The basemap's style is handed on as the JSON it is.
            api(libs.kotlinx.serialization.json)
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.ktor.client.mock)
        }
    }
}

// The tests read the parity cases as files, so a case that changes runs them again.
val parityFixtures = rootProject.layout.projectDirectory.dir("parity-fixtures")
tasks.withType<Test>().configureEach {
    inputs
        .dir(parityFixtures)
        .withPropertyName("parityFixtures")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("para.parityFixtures", parityFixtures.asFile.path)
}

tasks.withType<KotlinNativeSimulatorTest>().configureEach {
    inputs
        .dir(parityFixtures)
        .withPropertyName("parityFixtures")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    // The simulator hands on only what starts so, without the start.
    environment("SIMCTL_CHILD_PARA_PARITY_FIXTURES", parityFixtures.asFile.path)
}
