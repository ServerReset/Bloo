plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.bloo.uicommon"
    compileSdk = 37
    compileSdkMinor = 0

    defaultConfig {
        // <= the lowest consumer minSdk (phone 26, watch 30).
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests {
            // Robolectric compose tests (MorphButtonHoverTest) need the merged resources/manifest.
            isIncludeAndroidResources = true
        }
    }

    lint {
        // The same deliberate, non-actionable toolchain-noise ids :app, :wear and :shared
        // silence (see app/build.gradle.kts): a "newer dependency available" notice is a
        // toolchain decision, not a code finding. Any NEW finding still prints.
        disable += setOf("NewerVersionAvailable", "GradleDependency", "OldTargetApi")
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        // Warnings are errors: the tree compiles with none, so a new one fails the
        // build here instead of accumulating.
        allWarningsAsErrors.set(true)
        // Module-level opt-ins, matching what :app does -- a file needing
        // something rarer states that itself. Material3 is a dependency here
        // now, and its expressive components still carry the experimental
        // markers, so the same opt-ins :app declares are needed.
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
            "-opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
        )
    }
}

dependencies {
    // BlooColors (semantic ARGB Int constants) and other pure-Kotlin data --
    // :app already depends on :shared directly, so this adds nothing new to
    // its dependency graph, just lets uicommon composables reference the same
    // canonical constants instead of re-declaring (and silently drifting
    // from) their own copies.
    implementation(project(":shared"))
    // Foundation-only, pinned via a Compose BOM no newer than :app's own so
    // versions resolve consistently and Gradle upgrades, never downgrades.
    // Deliberately NO Material dependency: shared composables take
    // colours/specs as parameters instead, a boundary originally kept so
    // this module stayed neutral to compose.material3 vs. a since-removed
    // Wear OS companion app's own wear.compose.material3.
    val composeBom = platform("androidx.compose:compose-bom:2025.04.01")
    implementation(composeBom)
    // The SAME Compose :app ships. The BOM is older, so without these the shared glass would be
    // tested here against a different Compose than it runs on.
    implementation("androidx.compose.foundation:foundation:1.12.1")
    implementation("androidx.compose.ui:ui:1.12.1")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.animation:animation-core")
    implementation("androidx.compose.runtime:runtime")
    // LocalLifecycleOwner, for the loops here that must stop when the app is not on screen (RelativeTime). Same version as :app.
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    // BackHandler, for the dialog host. The SAME version both consumers pin, so this adds nothing to their classpaths.
    implementation("androidx.activity:activity-compose:1.13.0")
    // Icons needed for weatherIcon(); the material-icons artifact is pure ImageVector
    // data - no Material theme dependency - so it's safe to add here.
    implementation("androidx.compose.material:material-icons-extended")
    // Material3, for exactly one thing: the Text that RevealText draws with. The boundary this module
    // kept -- foundation only, colours and specs passed in as parameters -- existed to stay neutral
    // between compose.material3 and the Wear OS companion's own wear.compose.material3. That
    // neutrality is spent: the watch app depends on the phone Material3 itself, so a shared component
    // can use it without either side having to change what it is.
    // The SAME version :app pins. This module resolved material3 from the Compose BOM, which is
    // older, so anything moved here that uses a newer Material3 API failed to resolve at all --
    // LoadingIndicator did. Aligned before moving anything else across.
    implementation("androidx.compose.material3:material3:1.5.0-alpha29")
    // The glass surface's blur. The same versions :app and :wear use, so the glass is one glass.
    implementation("dev.chrisbanes.haze:haze:2.0.0")
    implementation("dev.chrisbanes.haze:haze-blur:2.0.0")
    implementation("dev.chrisbanes.haze:haze-glass:2.0.0")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit:2.2.20")
    // Robolectric compose hover test: real mouse MotionEvents into MorphButtonCore (no mouse
    // device exists on the lab hardware/emulators to dispatch them on a device).
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4:1.12.1")
    testImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation("org.robolectric:robolectric:4.18.1")
}
