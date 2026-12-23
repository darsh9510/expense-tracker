// Pure Kotlin (no Android): shared helpers such as money formatting and dates.
// Being plain Kotlin keeps it fast to test.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    // StateFlow for settings that every screen follows, such as the month start day (spec 18.1).
    api(libs.kotlinx.coroutines.core)
    testImplementation(libs.junit)
}
