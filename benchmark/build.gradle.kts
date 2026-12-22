plugins {
    id("com.android.test")
    id("androidx.baselineprofile")
}

android {
    namespace = "com.bloo.benchmark"
    compileSdk = 37
    compileSdkMinor = 0

    defaultConfig {
        minSdk = 26
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Mirror :app's distribution flavor dimension. The baselineprofile plugin asks for the
    // benchmark variant matching each app variant by attributes, and without the flavors it
    // reports "No variants exist" for the sideloadReleaseBaselineProfile configuration.
    flavorDimensions += "distribution"
    productFlavors {
        create("sideload") { dimension = "distribution" }
        create("play") { dimension = "distribution" }
    }

    targetProjectPath = ":app"
    experimentalProperties["android.experimental.self-instrumenting"] = true
}

dependencies {
    implementation("androidx.test.ext:junit:1.2.1")
    implementation("androidx.test.espresso:espresso-core:3.7.0")
    implementation("androidx.test.uiautomator:uiautomator:2.3.0")
    implementation("androidx.benchmark:benchmark-macro-junit4:1.4.1")
}
