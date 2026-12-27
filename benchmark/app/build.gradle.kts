// Built only inside a temporary checkout by benchmark/run.py.
plugins { alias(libs.plugins.androidApplication) }

android {
    namespace = "io.github.loshine.mrsvg.bench"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    // Older benchmark revisions only declare the major SDK version.
    versionCatalogs.named("libs").findVersion("android-compileSdkMinor").ifPresent {
        compileSdkMinor = it.requiredVersion.toInt()
    }

    defaultConfig {
        applicationId = providers.gradleProperty("benchmarkId").get()
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
        }
    }
}

dependencies { implementation(projects.svg) }
