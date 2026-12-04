// Pure Kotlin (no Android): shared helpers such as money formatting and dates.
// Being plain Kotlin keeps it fast to test.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    testImplementation(libs.junit)
}
