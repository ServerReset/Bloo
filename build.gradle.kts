plugins {
    // AGP 9.1.0 requires Gradle 9.3.1 (our current version)
    // AGP 8.1.4 is NOT compatible with Gradle 9.3.1 - causes NoSuchMethodError on DependencyHandler.module()
    // AGP 9.0+ provides built-in Kotlin support, so the kotlin.android plugin
    // is no longer applied. Compose and serialization compiler plugins remain.
    id("com.android.application") version "9.1.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.10" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.4.10" apply false
    id("androidx.baselineprofile") version "1.5.0" apply false
}
