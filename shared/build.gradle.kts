plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.bloo.bluelink.shared"
    compileSdk = 37
    compileSdkMinor = 0

    defaultConfig {
        // Must be <= the lowest consumer minSdk. The phone app targets 26 and the
        // watch app 30, so 26 keeps this library usable by both.
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        // The same deliberate, non-actionable toolchain-noise ids :app and :wear silence, for the
        // same reason (see app/build.gradle.kts): a "newer dependency available" notice is a
        // toolchain decision, not a code finding. Any NEW finding still prints.
        disable += setOf("NewerVersionAvailable", "GradleDependency", "OldTargetApi")
    }

    testOptions {
        unitTests.all {
            // Tests write temp files (the vault ones especially). On a machine whose /tmp has a
            // quota, that fails with EDQUOT -- the build VM does exactly that, which made eight
            // SecureVaultTest cases fail on a pristine checkout too. The build directory is always
            // writable, local to the checkout, and cleaned with it.
            it.systemProperty("java.io.tmpdir", project.layout.buildDirectory.get().asFile.absolutePath)
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        // Warnings are errors: the tree compiles with none, so a new one fails the
        // build here instead of accumulating.
        allWarningsAsErrors.set(true)
    }
}

dependencies {
    // Exposed with api(...) so :app picks up the model/networking types
    // transitively - these classes appear in its public signatures.
    api("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")
    api("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.datastore:datastore-preferences:1.2.1")
    implementation("androidx.security:security-crypto:1.1.0")
    implementation("com.squareup.okhttp3:okhttp:5.5.0")
    implementation("com.squareup.okhttp3:logging-interceptor:5.5.0")

    // Pure-JVM unit tests (CI: testDebugUnitTest). kotlin-test-junit maps
    // kotlin.test's @Test/assert* onto JUnit 4 AND pulls JUnit transitively, so
    // Android's testDebugUnitTest (a JUnit-4-based task) actually discovers and
    // runs the tests - the bare `kotlin-test` artifact provides only the assert
    // API with no runner, so no tests would be found. Version = project Kotlin 2.2.20.
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit:2.2.20")
    testImplementation("org.json:json:20240303")
}

// Off-device unit tests run on a plain JVM, where OkHttp's Android build cannot read its public-suffix list (an app asset that
// cookie handling needs): any test that takes cookies -- the Europe sign-in probe -- fails with "Unable to load
// PublicSuffixDatabase.list". Those tests get OkHttp's JVM build, the same API with the list on its classpath; the app keeps the
// Android build.
configurations.matching { it.name.endsWith("UnitTestRuntimeClasspath") }.configureEach {
    resolutionStrategy.dependencySubstitution {
        substitute(module("com.squareup.okhttp3:okhttp")).using(module("com.squareup.okhttp3:okhttp-jvm:5.5.0"))
    }
}
