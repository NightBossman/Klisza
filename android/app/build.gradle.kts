import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose)
    alias(libs.plugins.baselineprofile)
}

val signingProperties = Properties().apply {
    val localFile = file(System.getProperty("user.home") + "/.klisza/keystore.properties")
    if (localFile.isFile) localFile.inputStream().use { load(it) }
}
fun signingValue(name: String, environment: String): String? =
    providers.environmentVariable(environment).orNull ?: signingProperties.getProperty(name)

android {
    namespace = "pl.nightbosman.klisza"
    compileSdk = 37
    buildToolsVersion = libs.versions.android.build.tools.get()

    defaultConfig {
        applicationId = "pl.nightbosman.klisza"
        minSdk = 33
        targetSdk = 37
        versionCode = 10012
        versionName = "1.0.12"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        resourceConfigurations += "pl"
    }

    signingConfigs {
        create("release") {
            storeFile = signingValue("storeFile", "KLISZA_KEYSTORE_FILE")?.let { file(it) }
            storePassword = signingValue("storePassword", "KLISZA_STORE_PASSWORD")
            keyAlias = signingValue("keyAlias", "KLISZA_KEY_ALIAS")
            keyPassword = signingValue("keyPassword", "KLISZA_KEY_PASSWORD")
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        listOf("benchmarkRelease", "nonMinifiedRelease").forEach { variantName ->
            create(variantName) {
                initWith(getByName("release"))
                signingConfig = signingConfigs.getByName("debug")
                applicationIdSuffix = ".benchmark"
                matchingFallbacks += "release"
                proguardFiles("src/synthetic/proguard-rules.pro")
            }
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    sourceSets.named("androidTest") {
        assets.srcDir(rootProject.file("../tools/demo-media/fixtures/viewer"))
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    lint {
        abortOnError = true
        checkDependencies = true
    }
}

androidComponents {
    onVariants { variant ->
        val directory = if (variant.name in listOf("benchmarkRelease", "nonMinifiedRelease")) "src/synthetic/kotlin" else "src/regular/kotlin"
        variant.sources.kotlin?.addStaticSourceDirectory(directory)
        val diagnostics = if (variant.name == "release") "src/noDiagnostics/kotlin" else "src/diagnostics/kotlin"
        variant.sources.kotlin?.addStaticSourceDirectory(diagnostics)
    }
}

baselineProfile {
    automaticGenerationDuringBuild = false
    saveInSrc = true
    mergeIntoMain = true
    from(project(":benchmark"))
}

composeCompiler {
    stabilityConfigurationFiles.add(layout.projectDirectory.file("compose-stability.conf"))
}

dependencies {
    constraints {
        implementation(libs.serialization.core)
    }
    implementation(project(":core:model"))
    implementation(project(":core:data"))
    implementation(project(":core:media"))
    implementation(project(":core:files"))
    implementation(project(":core:transfer"))
    implementation(project(":core:designsystem"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.compose)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.coroutines)
    implementation(libs.profileinstaller)
    implementation(libs.work.runtime)
    implementation(libs.media3.exoplayer)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)
    implementation(libs.zxing.core)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.test.runner)
    androidTestImplementation(libs.room.testing)
    androidTestImplementation(libs.datastore.preferences)
    androidTestImplementation(libs.exifinterface)
    androidTestImplementation(libs.work.testing)
    debugImplementation(libs.compose.test.manifest)
    debugImplementation(libs.metrics.performance)
    "benchmarkReleaseImplementation"(libs.metrics.performance)
    "nonMinifiedReleaseImplementation"(libs.metrics.performance)
}

android.sourceSets.getByName("androidTest").assets.srcDir("../core/data/schemas")
android.sourceSets.getByName("androidTest").assets.srcDir(rootProject.file("../tools/demo-media/fixtures/cache-suggestions"))
android.sourceSets.getByName("androidTest").assets.srcDir(rootProject.file("../tools/demo-media/fixtures/cleaner"))
