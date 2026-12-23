import java.time.Duration

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    // Draws every screen as a picture in the tests (spec 9.6a). Test only: adds nothing to the APK.
    alias(libs.plugins.roborazzi)
}

// Signing: CI passes the release key through environment variables (from GitHub secrets).
// Locally, without them, builds fall back to the normal debug key.
val signingStoreFile: String? = System.getenv("SIGNING_STORE_FILE")

android {
    namespace = "com.darsh.expensetracker"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.darsh.expensetracker"
        minSdk = 31
        targetSdk = 36
        versionCode = (System.getenv("VERSION_CODE") ?: "1").toInt()
        versionName = System.getenv("VERSION_NAME") ?: "0.1.0-dev"

        // Cloud sync settings (spec 7.1), from GitHub secrets on CI. Empty locally: the app then works offline only.
        listOf("SUPABASE_URL", "SUPABASE_PUBLISHABLE_KEY", "GOOGLE_WEB_CLIENT_ID").forEach { name ->
            buildConfigField("String", name, "\"" + (System.getenv(name) ?: "").trim() + "\"")
        }

        // Only the processor family the Samsung S25 uses (64-bit ARM). This drops three
        // unused copies of the database encryption library (D-13).
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    signingConfigs {
        if (signingStoreFile != null) {
            create("release") {
                storeFile = file(signingStoreFile)
                storePassword = System.getenv("SIGNING_STORE_PASSWORD")
                keyAlias = System.getenv("SIGNING_KEY_ALIAS")
                keyPassword = System.getenv("SIGNING_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        // "debug" is the test build: it shows the developer switch.
        // Both build types use the same key, so either installs over the other and keeps data.
        // R8 removes every library class the app never uses and shrinks the rest (D-13).
        debug {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (signingStoreFile != null) signingConfig = signingConfigs.getByName("release")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (signingStoreFile != null) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources {
            excludes += listOf("DebugProbesKt.bin", "META-INF/*.version", "META-INF/**/*.kotlin_module", "kotlin/**")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all { test ->
            // Name each test in the log as it finishes, so a slow or stuck one is easy to find.
            test.testLogging {
                events("passed", "failed", "skipped")
                // The screen tests' card check prints its findings (lines starting "CARD CHECK").
                showStandardStreams = System.getenv("CARD_CHECK") == "1"
            }
            // A stuck test fails the build after 15 minutes instead of using up the whole job.
            test.timeout.set(Duration.ofMinutes(15))
        }
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:database"))
    implementation(project(":core:designsystem"))
    implementation(project(":feature:transactions"))
    implementation(project(":feature:accounts"))
    implementation(project(":feature:splits"))
    implementation(project(":feature:investments"))
    implementation(project(":feature:subscriptions"))
    implementation(project(":feature:planning"))
    implementation(project(":feature:reports"))
    implementation(project(":feature:ai"))
    implementation(project(":feature:sync"))

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.work.runtime.ktx)
    // The home screen widget (spec 9.2).
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.hilt.viewmodel.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit)
    // Screen pictures (spec 9.6a): the whole app in the tests, with a database in memory.
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.hilt.android.testing)
    kspTest(libs.hilt.compiler)
    testImplementation(libs.androidx.work.testing)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.compose.ui.test.manifest)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.room.runtime)
}
