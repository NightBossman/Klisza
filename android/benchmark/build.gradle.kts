plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.baselineprofile)
}

android {
    namespace = "pl.nightbosman.klisza.benchmark.tests"
    compileSdk = 37
    buildToolsVersion = libs.versions.android.build.tools.get()
    defaultConfig {
        minSdk = 33
        targetSdk = 37
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    targetProjectPath = ":app"
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

baselineProfile {
    useConnectedDevices = true
}

dependencies {
    implementation(libs.benchmark)
    implementation(libs.androidx.junit)
    implementation(libs.test.runner)
    implementation(libs.uiautomator)
}

androidComponents {
    onVariants { variant ->
        variant.instrumentationRunnerArguments.put("targetAppId", "pl.nightbosman.klisza.benchmark")
    }
}

tasks.register("connectedBenchmarkAndroidTest") {
    group = "verification"
    dependsOn("connectedBenchmarkReleaseAndroidTest")
}
