plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("androidx.baselineprofile")
}

// The plain privacy policy the app's viewer shows comes from docs/ (the GitHub Pages site). It is copied into the build here, so
// changing the page changes what the app shows, and no code or copy in the app needs editing. Each variant registers the copy as a
// generated assets directory (see androidComponents below), so the tasks that read assets depend on it and nothing else does: a
// blanket dependsOn on every task made even `clean` and `help` copy it.
abstract class CopyPrivacyPolicy : DefaultTask() {
    @get:InputFile
    abstract val source: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun copy() {
        val out = outputDir.get().asFile
        out.mkdirs()
        source.get().asFile.copyTo(out.resolve("privacy-plain.html"), overwrite = true)
    }
}

android {
    namespace = "com.bloo.bluelink"
    compileSdk = 37
    compileSdkMinor = 0

    defaultConfig {
        applicationId = "com.bloo.bluelink"
        minSdk = 26
        targetSdk = 36
        // Bloo has no marketing version. The version IS the release: every push publishes a new
        // "build-<run number>" GitHub Release with the APK attached, and the app labels itself with
        // that same run number (see UpdateApi.buildLabel). versionName mirrors it so Settings > Apps
        // agrees, and versionCode IS the run number so each build cleanly supersedes the last on
        // install. A local (unstamped) build falls back to 1 / "dev".
        val runNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0
        // The MAJOR number: 0 for an ordinary build, and the number the CI reads off a `major-N` tag
        // otherwise. Only a major build is published to Google Play (see the workflow), so this is the
        // one thing that makes a build a release rather than just the next CI run.
        //
        // versionCode stays the run number -- it is monotonic by construction, which is all Play
        // requires -- and the major rides in versionName, which Play only shows to you. Deliberately
        // not a semantic version: Bloo's identity is "which build", and a major says "this one is a
        // release", not "1.4.2".
        val major = System.getenv("BLOO_MAJOR")?.toIntOrNull() ?: 0
        versionCode = runNumber.coerceAtLeast(1)
        versionName = when {
            major > 0 && runNumber > 0 -> "major $major · build $runNumber"
            runNumber > 0 -> "build $runNumber"
            else -> "dev"
        }
        vectorDrawables { useSupportLibrary = true }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // The GitHub Actions run number that produced this APK (0 for a local/dev
        // build, which UpdateChecker treats as "nothing to compare against" and
        // skips). Bloo isn't on the Play Store and doesn't reliably cut tagged
        // Releases, so this - not versionCode - is what "is there a newer build"
        // actually compares.
        buildConfigField("int", "BUILD_RUN_NUMBER", System.getenv("GITHUB_RUN_NUMBER") ?: "0")
        // True only for the benchmark build type: a release-like build that still carries the
        // debug fixtures, so the sample garage can be shown without a real account.
        buildConfigField("boolean", "BENCHMARK", "false")
        // The major this build was cut for, 0 for an ordinary push. It rides in versionName for Play
        // to show, and it is ALSO the app's only signal for which testing track it came from: a major
        // build is published to CLOSED testing, an ordinary one to INTERNAL. See UpdateRuntime.playUrl.
        buildConfigField("int", "BLOO_MAJOR", "$major")
        // The branch this build came from, so the update checker compares against
        // builds of the SAME branch. run_number increments globally across all
        // branches, so checking a fixed branch both missed newer builds of the
        // installed branch and could offer a higher-numbered build of a different
        // branch that lacks the code the user is running.
        buildConfigField("String", "BUILD_BRANCH", "\"${System.getenv("GITHUB_REF_NAME") ?: ""}\"")
    }

    /**
     * How this build gets its updates, and what it may do to get them.
     *
     *  - `sideload` is the build users install from the rolling GitHub Release. It polls for a newer
     *    CI build and installs the APK itself, silently through Shizuku where that is available.
     *  - `play` is the build that goes to Google Play. Play forbids an app distributed on Play from
     *    updating itself, so this flavor carries no REQUEST_INSTALL_PACKAGES and no Shizuku code at
     *    all (see src/sideload/AndroidManifest.xml and the flavor-only dependencies below), and gets
     *    its updates through the Play In-App Updates API instead.
     *
     * Both keep the SAME applicationId, so a user can move between them and back without uninstalling
     * -- the signature matches and the versions climb the same way.
     */
    flavorDimensions += "distribution"
    productFlavors {
        create("sideload") {
            dimension = "distribution"
            buildConfigField("boolean", "PLAY_DISTRIBUTION", "false")
            // Sideload APKs ship to the Pixel (arm64) and the x86_64 emulators only: carrying the
            // x86 and armeabi ONNX runtimes (~65 MB) buys nothing there. Play bundles still split per ABI.
            ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
        }
        create("play") {
            dimension = "distribution"
            buildConfigField("boolean", "PLAY_DISTRIBUTION", "true")
        }
    }

    signingConfigs {
        // Debug builds only. This is the standard Android development key -- published in every
        // copy of the SDK, password "android" -- and it is checked in so that local debug builds
        // and the emulator are reproducible. It must never reach a release artifact.
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        // The Play upload key, read from the environment so it is never in the repo and never in a
        // build log. Play App Signing holds the real app-signing key, so this one only has to be
        // consistent across uploads -- and it can be reset in the console if it is ever lost.
        System.getenv("BLOO_UPLOAD_STORE_FILE")?.let { path ->
            create("upload") {
                storeFile = file(path)
                storePassword = System.getenv("BLOO_UPLOAD_STORE_PASSWORD")
                keyAlias = System.getenv("BLOO_UPLOAD_KEY_ALIAS")
                keyPassword = System.getenv("BLOO_UPLOAD_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
            // A separate package, so a debug build installs next to the release app instead of replacing it (the release is signed with
            // the real key, which a debug install cannot overwrite) and keeps its own settings and sign-in.
            applicationIdSuffix = ".debug"
        }
        // A release-like build for honest performance numbers: R8 on, not debuggable, signed
        // with the dev key and installed beside the others (".bench"), so the Pixel can be
        // profiled without the debug build's source-information overhead.
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".bench"
            isDebuggable = false
            matchingFallbacks += listOf("release")
            buildConfigField("boolean", "BENCHMARK", "true")
        }
        release {
            // Shrinking on, renaming off (-dontobfuscate lives in proguard-rules.pro,
            // with the reasoning). This file's proguardFiles have been declared since
            // the project was created while minify stayed false, so every rule in them
            // -- including the serializer keeps -- was dead configuration that looked
            // like protection. isShrinkResources is deliberately NOT enabled: it can
            // drop resources that are only ever referenced by name.
            isMinifyEnabled = true
            // The Play upload key, and nothing else. There is deliberately no fallback to the
            // development key: that fallback is what let a release go out signed by a certificate
            // anyone can reproduce, and the fallout was every install of it becoming unupdatable.
            // Without the key in the environment this comes out UNSIGNED -- which installs nowhere
            // and uploads nowhere, and which the workflow refuses to publish (see the "Require the
            // real signing key" step in .github/workflows/android.yml). A build that cannot be
            // signed correctly should fail loudly, not quietly impersonate itself.
            signingConfig = signingConfigs.findByName("upload")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Embed native debug symbols in the bundle. Play warned that the bundle "contains native
            // code, and you've not uploaded debug symbols" -- a dependency brings a .so (ML Kit), and
            // without these every native crash or ANR arrives as an unreadable stack. One line here is
            // the whole fix: Play reads them out of the AAB.
            ndk { debugSymbolLevel = "SYMBOL_TABLE" }
        }
        // The baseline-profile generator installs this variant beside an already-installed Bloo
        // (which carries a different signing key), so it needs an application id of its own:
        // otherwise the install fails with INSTALL_FAILED_UPDATE_INCOMPATIBLE.
        maybeCreate("nonMinifiedRelease").apply { applicationIdSuffix = ".profile" }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    sourceSets {
        // The fixture receivers join the benchmark build through androidComponents.onVariants
        // below: registering the directory here compiled nothing on AGP 9 (verified: no receiver
        // class in the benchmark output, so the seeding broadcast died ClassNotFound).
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests {
            // Robolectric car-app tests (GarageCarScreenTest) need the merged resources/manifest.
            isIncludeAndroidResources = true
        }
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    lint {
        // Two deliberate, non-actionable warnings, silenced by id (not a blanket baseline) so
        // any NEW finding still fails/prints:
        //  - NewerVersionAvailable/GradleDependency: haze is pinned to 1.7.0 on purpose (2.0's
        //    factory/input/style renderer rewrite needs a visual re-tune of the status-bar and
        //    glass chrome this environment cannot verify), and a "newer Gradle/AGP" notice is a
        //    toolchain decision, not a code bug.
        //  - OldTargetApi: targetSdk 36 is the newest the toolchain here ships; bumped as
        //    tooling allows, not on a lint nudge.
        //  - IntentWithNullActionLaunch: a verified false positive on lint 9.1.0. The four sites are explicit by
        //    component (Intent(context, Activity::class.java)) or carry ACTION_VIEW, and lint flags them anyway,
        //    ignoring both @Suppress and @SuppressLint (checked by re-running it after each attempt).
        disable += setOf("NewerVersionAvailable", "GradleDependency", "AndroidGradlePluginVersion", "OldTargetApi", "IntentWithNullActionLaunch")
        // Current targetSdk is intentional; see above.
        checkOnly += listOf()
    }
}

androidComponents {
    onVariants { variant ->
        // The fixture receivers are debug-only sources, but the benchmark build needs them: it
        // is not debuggable, so adb has no run-as and no real account is signed in there.
        if (variant.buildType == "benchmark") {
            variant.sources.java?.addStaticSourceDirectory("src/debug/java")
            variant.sources.kotlin?.addStaticSourceDirectory("src/debug/java")
        }
        val copyPrivacy = tasks.register<CopyPrivacyPolicy>("copy${variant.name.replaceFirstChar { it.uppercase() }}PrivacyPolicy") {
            source.set(rootProject.file("docs/privacy-plain.html"))
        }
        variant.sources.assets?.addGeneratedSourceDirectory(copyPrivacy, CopyPrivacyPolicy::outputDir)
        // No x86_64 exclusion here (there used to be one, to halve the sideload APK once the ONNX
        // Runtime arrived): an arm64-only sideload APK on an x86_64 device (Chromebook, emulator)
        // falls back to Berberis ARM translation, which segfaults in native code at launch. The
        // flavor abiFilters above are the single source of which ABIs ship (arm64-v8a + x86_64);
        // Play splits its own bundle per ABI.
        // The sideload APK keeps the plain name: it is what the rolling GitHub Release has always
        // attached, and the in-app updater matches on exactly that name (see UpdateApi). The Play
        // flavor is uploaded as an AAB, so its APK name only has to be distinct.
        val name = if (variant.flavorName == "play") "Bloo-play.apk" else "Bloo.apk"
        variant.outputs.forEach { output ->
            if (output is com.android.build.api.variant.impl.VariantOutputImpl) {
                output.outputFileName = name
            }
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        // Warnings are errors: the tree compiles with none, so a new one fails the
        // build here instead of accumulating.
        allWarningsAsErrors.set(true)
        // The four opt-ins every UI file used to restate in its own
        // @file:OptIn(...) header -- roughly ninety copies of the same block.
        // Opting in at the module level moves the declaration to one place; a
        // file that needs something rarer (Haze, Coil) still states that itself.
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
            "-opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi",
        )
    }
}

// Classes the Compose compiler must treat as STABLE even though it does not
// compile them itself. See compose-stability.conf, which is deliberately just
// the pattern list -- the explanation lives here so that file has nothing in it
// for the compiler to parse but class patterns.
//
// Everything in com.bloo.bluelink.data lives in :shared, a plain
// android.library with no Compose compiler plugin (it is shared with the watch
// and has no UI in it). The compiler cannot infer stability for a class it did
// not compile, so it assumes the worst: Vehicle, VehicleStatus, GeoLocation,
// Weather, EvTrip, ClimatePreset, SeatConfig, Powertrain and the rest were all
// UNSTABLE to this module.
//
// Skippability is all-or-nothing per call site, so one unstable parameter makes
// a composable non-skippable whatever the others are. VehicleDetailContent
// takes a Vehicle and hands it to the whole pebble column, so the car pages
// could never skip -- and every other stability fix aimed at them (@Immutable
// on UiState, @Stable on AppViewModel) was blocked behind this one and could
// not show any effect on its own.
//
// The claim is true of these types: data classes of vals parsed from JSON or
// read from disk, no mutable collection fields, and no var fields anywhere in
// the package (the only vars in it are locals inside functions). Keep it that
// way -- a var added there makes this a lie, and the symptom is a STALE ui,
// not a slow one.
//
// Measured with the Compose compiler's metrics report: 836 of 1218
// composables are skippable with this list, 819 without it.
composeCompiler {
    stabilityConfigurationFiles.add(
        rootProject.layout.projectDirectory.file("compose-stability.conf"),
    )
}

// One version of error_prone_annotations for the app and its instrumented tests. The image codecs' transitive
// dependencies pinned it strictly to 2.15.0, which the test libraries (espresso) cannot resolve alongside.
configurations.all {
    resolutionStrategy.force("com.google.errorprone:error_prone_annotations:2.30.0")
}

dependencies {
    val composeUi = "1.12.1"

    // Shared networking / auth / model layer.
    implementation(project(":shared"))
    // Shared foundation-only Compose components (custom slider, WiggleText, etc.).
    implementation(project(":uicommon"))
    // AutoLock's optional confirmation signals: geofencing (left the car's parking spot)
    // and Activity Recognition (driving -> walking), plus the fused location read used to
    // register/confirm a geofence. See app/.../autolock/.
    implementation("com.google.android.gms:play-services-location:21.4.0")
    // Phone side of the watch sync (Wearable Data Layer). See app/.../wear/.
    implementation("com.google.android.gms:play-services-wearable:20.0.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.11.0")

    // Installs the baseline profile packaged at assets/dexopt/baseline.prof so ART can
    // partially AOT-compile ahead of first use, instead of interpreting everything until
    // background dexopt eventually happens.
    //
    // We ship no profile of our own (generating one needs a device or emulator running
    // Macrobenchmark, and CI has neither) -- but AGP already MERGES the baseline profiles
    // that Compose and the other AndroidX AARs ship into the APK, and without this library
    // that merged asset is inert on the devices that need it most. Per Google's own
    // compilation-behaviour table, on API 24-27 "Baseline Profiles are installed by
    // androidx.profileinstaller on the first run WHEN THE APP MODULE DEFINES THIS
    // DEPENDENCY"; from API 28 it is Play that applies them at install time. minSdk here is
    // 26, so two supported API levels had no delivery mechanism at all.
    //
    // It matters above 27 too, for a reason specific to how this app is distributed: the
    // same docs warn that "non-Google-Play-Store app distribution channels might not support
    // using Baseline Profiles at installation", and Bloo is sideloaded from a GitHub
    // Release. So the install-time path Play would provide never runs for anyone, on any API
    // level, and this is what puts the profile in place for the next dexopt pass.
    //
    // Depends on the release build being minified, which it now is -- the docs are explicit
    // that "your release build should always have isMinifyEnabled = true", since R8 rewrites
    // the profile's rules to match the shrunk code.
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")

    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
    // collectAsStateWithLifecycle() -- same 2.8.7 line as the two lifecycle artifacts above,
    // which ship together and are meant to be pinned in lockstep. Lets every StateFlow
    // collector in the UI pause while the app is backgrounded (below STARTED) instead of
    // collecting -- and preparing a recomposition for -- state nobody can see.
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation("androidx.activity:activity-compose:1.13.0")
    // Fold posture on foldables (flex mode, flip-phone sizing).
    implementation("androidx.window:window:1.4.0")
    // The password manager's saved logins, asked for through one system sheet (the sign-in screen's "Use a saved login"). The
    // play-services-auth half is what serves it before Android 14, where managers are not Credential Manager providers yet.
    implementation("androidx.credentials:credentials:1.5.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.5.0")
    // Only FragmentActivity is used (MainActivity / BiometricAuth); no fragment-ktx
    // extensions are called, so the plain `fragment` artifact is the honest dependency.
    implementation("androidx.fragment:fragment:1.9.1")

    implementation("androidx.compose.ui:ui:$composeUi")
    implementation("androidx.compose.ui:ui-graphics:$composeUi")
    implementation("androidx.compose.foundation:foundation:$composeUi")

    // Material 3 Expressive - the Expressive components (ButtonGroup,
    // SplitButtonLayout, FloatingToolbar, LoadingIndicator) live in 1.5.0-alpha.
    implementation("androidx.compose.material3:material3:1.5.0-alpha29")
    implementation("androidx.compose.material:material-icons-extended:1.7.8")

    implementation("androidx.datastore:datastore-preferences:1.2.1")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.exifinterface:exifinterface:1.4.2")
    // Chrome Custom Tabs for opening Hyundai/Genesis links in-app
    implementation("androidx.browser:browser:1.10.0")
    // Background service/door alerts
    implementation("androidx.work:work-runtime-ktx:2.12.0")
    // The homescreen widget (see widget/BlooWidget.kt).
    implementation("androidx.glance:glance-appwidget:1.1.1")

    // Real car photos (URL or the system photo picker)
    implementation("io.coil-kt:coil-compose:2.7.0")
    // AVIF and JPEG XL photos: the platform decodes neither everywhere, so these two decoders read them.
    implementation("io.github.awxkee:avif-coder:3.0.0")
    implementation("io.github.awxkee:jxl-coder:3.0.0-alpha05")

    // Real backdrop blur for StatusBarScrim (Widgets.kt) -- Modifier.blur() only
    // affects what the modifier's OWN node draws, which for a scrim is just its own
    // flat gradient; blurring a smooth gradient with no detail in it is a visual
    // no-op regardless of API level, which is why the status bar scrim never actually
    // looked blurred. Haze captures the content behind an overlay into its own layer
    // and blurs THAT, the actual "frosted glass" effect this needed. Pinned to the
    // last 1.x release, before the 2.0 pluggable-effects rewrite changed hazeEffect's
    // own configuration shape.
    implementation("dev.chrisbanes.haze:haze:2.0.0")
    // The built-in Blur effect (HazeBlurStyle/hazeBlur), split out of the core artifact in 2.0.
    implementation("dev.chrisbanes.haze:haze-blur:2.0.0")
    // Glass: refraction, chromatic dispersion and a specular rim on top of the blur (AGSL on API 33+,
    // Haze's own simplified renderer below). Used for floating elements.
    implementation("dev.chrisbanes.haze:haze-glass:2.0.0")



    // On-device Gemini Nano (ML Kit GenAI) - optional AI summaries; gated at
    // runtime by feature availability so unsupported devices simply hide it.
    implementation("com.google.mlkit:genai-summarization:1.0.0-beta1")
    // Gemini Nano free-form reading of a request (ML Kit Prompt API), for search and scheduling. Version from the ML Kit release notes; CI confirms it resolves.
    implementation("com.google.mlkit:genai-prompt:1.0.0-beta1")

    // Play-free watch install: the phone pairs with the watch's Wireless debugging and sideloads
    // the watch APK (see WatchAdbInstaller). Conscrypt supplies TLS 1.3 below Android 10.
    "sideloadImplementation"("com.github.MuntashirAkon:libadb-android:3.1.1")
    "sideloadImplementation"("org.conscrypt:conscrypt-android:2.5.3")
    "sideloadImplementation"("org.bouncycastle:bcpkix-jdk15to18:1.81")
    // bcpkix asks for its helpers as a range ([1.81,1.82)); resolving a range lists the repositories' versions, and a failed listing on
    // one repository broke the screenshot build. Pinned exactly, nothing needs listing.
    constraints {
        "sideloadImplementation"("org.bouncycastle:bcutil-jdk15to18") { version { strictly("1.81") } }
        "sideloadImplementation"("org.bouncycastle:bcprov-jdk15to18") { version { strictly("1.81") } }
    }

    implementation("com.squareup.okhttp3:okhttp:5.5.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")
    // The 3D car (Filament renders it; gltfio loads the model). Same versions as open-blue-android.
    implementation("com.google.android.filament:filament-android:1.54.5")
    implementation("com.google.android.filament:gltfio-android:1.54.5")
    implementation("com.google.android.filament:filament-utils-android:1.54.5")
    // The on-device models for the 3D surroundings (depth, detection, inpainting), run by ONNX Runtime. 1.20 shipped a native library
    // that is not 16 KB aligned, which phones with 16 KB memory pages cannot load and Play now refuses; later releases are aligned.
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.31.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    // The Play flavor's update path: Play's own In-App Updates API. Play owns the download and the
    // install, so that flavor carries no installer code of its own at all (see the flavors above).
    implementation("com.google.android.play:app-update-ktx:2.1.0")
    // The car surface (Android Auto / Automotive templates): the garage shown on the car display.
    implementation("androidx.car.app:app:1.7.0")
    implementation("androidx.car.app:app-projected:1.7.0")
    // Android XR: spatial panels when the app runs in Full Space on an XR device (plain 2D elsewhere).
    implementation("androidx.xr.compose:compose:1.1.0-alpha01")
    implementation("androidx.xr.scenecore:scenecore:1.1.0-alpha03")
    implementation("androidx.xr.runtime:runtime:1.1.0-alpha04")
    // Only needed by the minified build: R8 resolves the XR extension classes through this stub.
    compileOnly("com.android.extensions.xr:extensions-xr:1.5.0")

    // Shizuku (optional): silent APK install for the self-update flow via local ADB.
    // `api`/`provider` ship; `:hidden-api-stub` is compileOnly (framework PackageInstaller
    // AIDL stubs, never in the APK); hiddenapibypass lifts the runtime non-SDK block on
    // the reflected hidden constructors. All gated at runtime by Shizuku.pingBinder().
    "sideloadImplementation"("dev.rikka.shizuku:api:13.1.5")
    "sideloadImplementation"("dev.rikka.shizuku:provider:13.1.5")
    "sideloadImplementation"("org.lsposed.hiddenapibypass:hiddenapibypass:6.1")
    "sideloadCompileOnly"(project(":hidden-api-stub"))

    // Pure-JVM unit tests (CI: testDebugUnitTest), same setup and rationale as
    // :shared -- kotlin-test-junit maps kotlin.test's @Test/assert* onto JUnit 4
    // and pulls JUnit transitively, so the Android unit-test task actually
    // discovers them. Version = project Kotlin 2.2.20.
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit:2.2.20")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("androidx.car.app:app-testing:1.7.0")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("androidx.glance:glance-appwidget-testing:1.1.1")
    testImplementation("androidx.compose.ui:ui-test-junit4:1.12.1")
    debugImplementation("androidx.compose.ui:ui-test-manifest:1.12.1")

    baselineProfile(project(":benchmark"))
    implementation("androidx.concurrent:concurrent-futures:1.2.0")
    implementation("androidx.concurrent:concurrent-futures-ktx:1.2.0")
}
// Robolectric installs its own OpenSSL provider and cannot load the conscrypt JNI on the JVM,
// so unit tests run without it (the phone build keeps it: it serves TLS on old Android versions).
configurations.configureEach {
    if (name.contains("UnitTest") && name.endsWith("RuntimeClasspath")) exclude(group = "org.conscrypt")
}

// conscrypt 16 KB advisory accepted: libadb loads Conscrypt when present (TLS 1.3 below Android 10), and its
// libconscrypt_jni.so has an unaligned GNU_RELRO (2.5.3 and 2.10.0 alike; LOAD is aligned, so it loads).
// The warning is for the sideload APK only: the Play build does not include that dependency.
