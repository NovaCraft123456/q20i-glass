// AGP 8.13.0 + Gradle 8.13 + Kotlin 2.1.20, chosen for compileSdk 37 support
// and compatibility with the validated offline dependency cache.
plugins {
    id("com.android.application") version "8.13.0" apply false
    id("org.jetbrains.kotlin.android") version "2.1.20" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.20" apply false
}
