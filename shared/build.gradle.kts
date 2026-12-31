plugins {
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.android.lint)
    alias(libs.plugins.kotlin.multiplatform)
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
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}
