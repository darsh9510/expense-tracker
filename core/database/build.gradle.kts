// The encrypted on-phone database (Room). All tables from docs/DATABASE.md live here.
plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.darsh.expensetracker.core.database"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
    defaultConfig {
        minSdk = 31
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":core:common"))
    testImplementation(libs.junit)
}
