# R8 configuration for the release build.
#
# --- Why -dontobfuscate ---------------------------------------------------------
# Shrinking is ON (isMinifyEnabled = true); RENAMING is deliberately left off.
# Two reasons, and the first is decisive:
#
#  1. This build cannot be verified before it ships. CI has no emulator, so a
#     release APK is never RUN anywhere -- `assembleRelease` proves R8 completed,
#     not that the app works. (Run once by hand: on the API 37 emulator the
#     benchmark APK installs, launches, renders the sign-in screen and survives
#     country/brand switching with no crash and no reflection failure in the
#     log -- a start, not a substitute for exercising a signed-in app.) Renaming is the half of R8 whose failures land at
#     RUNTIME rather than at build time: a missing keep renames or strips a class
#     and the crash surfaces in the user's hands, not in the build log. Shrinking's
#     failures are overwhelmingly build-time. So take the half that CI can verify.
#  2. Stack traces stay readable. This app shows its own log to the user (AppLog,
#     the in-app diagnostics), and nothing in the release pipeline uploads a
#     mapping file -- so an obfuscated crash would be undecipherable by the one
#     person able to report it.
#
# Turning renaming on later is a one-line deletion here, but do it only after a
# release APK has actually been installed and exercised: sign-in, a Drive sync.
-dontobfuscate

# --- kotlinx.serialization ------------------------------------------------------
# Every persisted setting, cached response and the settings backup format are
# kotlinx.serialization. A stripped $$serializer does not fail the build; it
# fails the decode, at runtime.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class **$$serializer { *; }
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}

# Scoped to com.bloo.bluelink.** and NOT com.bloo.bluelink.data.** as it was.
# The old scope shipped with a comment asserting that data/ "is where every
# @Serializable type in this app actually lives -- verified". That was wrong: at
# least one persisted @Serializable type (com.bloo.bluelink.ui.CustomPaletteData,
# Theme.kt) lives outside data/, and R8 would have quietly stripped it, with no
# build warning -- the symptom would just be an empty custom palette list.
-keep,includedescriptorclasses class com.bloo.bluelink.**$$serializer { *; }
-keepclassmembers class com.bloo.bluelink.** {
    *** Companion;
}

# --- WorkManager ----------------------------------------------------------------
# Nine CoroutineWorkers, each instantiated REFLECTIVELY by WorkManager's default
# WorkerFactory from a class name persisted in its own database. No call site
# references them by type at construction, so shrinking has no reason to believe
# the two-arg constructor is live. work-runtime ships consumer rules of its own,
# but a redundant keep costs nothing and the failure mode here is runtime-only and
# invisible: an alert, a widget refresh or a Drive sync that silently never runs
# again after an update.
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# WorkManager's OWN internal Room database (WorkDatabase) hit the same problem from
# the other direction: this app's first real release run crashed cold on
# "Failed to create an instance of class androidx.work.impl.WorkDatabase" the moment
# anything first touched WorkManager (WorkManagerInit.of(), on a background thread --
# see that class's own doc for why the automatic androidx.startup initializer is
# disabled here). Room resolves its generated `WorkDatabase_Impl` implementation via a
# `Class.forName(...)` call built from a STRING at runtime, not a static reference R8's
# analysis can see -- so plain shrinking strips the generated class as apparently
# unreferenced. work-runtime's own consumer rules normally cover this for the default
# auto-init path; they evidently don't reliably survive this app's manual/deferred one,
# and this was never actually exercised before now (see the file-level comment on
# -dontobfuscate above -- assembleRelease succeeding was never proof of this).
-keep class androidx.work.impl.** { *; }

# --- Optional / reflective third parties ----------------------------------------
# Shizuku is OPTIONAL, gated at runtime behind Shizuku.pingBinder(), and its
# provider reaches hidden platform constructors. R8 must not fail the build over
# references it cannot resolve.
#
# ShizukuInstaller's own getDeclaredField("installFlags") targets
# PackageInstaller.SessionParams -- a PLATFORM class, which R8 never renames or
# removes, so that call site needs no keep at all.
-dontwarn rikka.shizuku.**
-dontwarn dev.rikka.shizuku.**
-keep class rikka.shizuku.** { *; }

# Watch sideload over ADB: libadb loads Conscrypt by name and pairs with BouncyCastle.
-keep class org.conscrypt.** { *; }
-keep class io.github.muntashirakon.adb.** { *; }
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn io.github.muntashirakon.adb.**

# --- ML Kit GenAI (on-device Gemini Nano) -----------------------------------------
# The availability check and inference reach the system AI service through generated binder/AIDL
# classes and parcelables; a stripped one fails at runtime, silently, as "AI unavailable". Keep the
# SDK whole and do not fail the build over optional references.
# AGP 9 runs R8 in strict mode, where `-keep class A { *; }` no longer keeps A's constructors, so they
# are named, and the surrounding ML Kit and Play-services internals the SDK reflects over are kept too.
-keep class com.google.mlkit.genai.** { <init>(...); *; }
-keep class com.google.mlkit.common.** { <init>(...); *; }
-keep class com.google.android.gms.internal.mlkit_genai** { <init>(...); *; }
-dontwarn com.google.mlkit.genai.**
-dontwarn com.google.android.gms.internal.mlkit_genai**
-dontrepackage

# --- Debug fixture receivers (benchmark build only) ------------------------------
# The benchmark build compiles src/debug in so adb can seed the sample garage without an
# account, but nothing references the receivers in code and R8 strips them anyway: the
# broadcast then dies with ClassNotFoundException on the bench install. Keep them (absent
# from release, where these rules match nothing).
-keep class com.bloo.bluelink.DebugFixturesReceiver { <init>(...); *; }
-keep class com.bloo.bluelink.autolock.AutoLockDebugReceiver { <init>(...); *; }
