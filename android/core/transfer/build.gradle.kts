plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "pl.nightbosman.klisza.core.transfer"
    compileSdk = 37
    buildToolsVersion = libs.versions.android.build.tools.get()
    defaultConfig { minSdk = 33 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

dependencies {
    implementation(project(":core:data"))
    implementation(project(":core:model"))
    implementation(libs.coroutines)
    implementation(libs.serialization.json)
    testImplementation(libs.junit)
}
