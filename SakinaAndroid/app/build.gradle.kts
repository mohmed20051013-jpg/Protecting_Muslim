plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("app.cash.paparazzi")
}

android {
    namespace = "com.sakina.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.sakina.app"
        minSdk = 21
        targetSdk = 35
        versionCode = 46
        versionName = "1.6.38"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // java.time on Android 5 and 6 comes from the desugared library.
        isCoreLibraryDesugaringEnabled = true
    }
    kotlinOptions { jvmTarget = "17" }
    // The phone already carries this app signed with the debug key, so the
    // release build signs with the same key: the update installs straight over
    // it without an uninstall, and the download is small enough to hand over.
    signingConfigs {
        create("shared") {
            storeFile = file(System.getProperty("user.home") + "/.android/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("shared")
        }
    }
    buildFeatures { compose = true }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.core:core-ktx:1.15.0")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.4")
    testImplementation("junit:junit:4.13.2")
}

/**
 * Every build refuses to run if a locale is missing strings. A missing key does
 * not crash at runtime: it silently falls back to فصحى, so a Russian reader gets
 * an Arabic line in the middle of a Russian screen. This makes that a build error.
 */
val localeParity by tasks.registering(Exec::class) {
    workingDir = rootProject.projectDir
    commandLine("python3", "tools/locale_parity.py")
}
tasks.named("preBuild") { dependsOn(localeParity) }

// The promo frame renderer takes its range from the command line, and a different
// range is a different input, so gradle re-runs the task instead of skipping it.
tasks.withType<Test>().configureEach {
    listOf("promo.start", "promo.end").forEach { key ->
        System.getProperty(key)?.let { systemProperty(key, it) }
    }
}
