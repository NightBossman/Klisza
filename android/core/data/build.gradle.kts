plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

android {
    namespace = "pl.nightbosman.klisza.core.data"
    compileSdk = 37
    buildToolsVersion = libs.versions.android.build.tools.get()
    defaultConfig {
        minSdk = 33
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

room { schemaDirectory("$projectDir/schemas") }

dependencies {
    api(project(":core:model"))
    implementation(libs.room.runtime)
    implementation(libs.coroutines)
    ksp(libs.room.compiler)
    testImplementation(libs.junit)
}
