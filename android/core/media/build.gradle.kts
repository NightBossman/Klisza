plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "pl.nightbosman.klisza.core.media"
    compileSdk = 37
    buildToolsVersion = libs.versions.android.build.tools.get()
    defaultConfig { minSdk = 33 }
    buildTypes {
        listOf("benchmarkRelease", "nonMinifiedRelease").forEach { variantName ->
            create(variantName) {
                initWith(getByName("release"))
                matchingFallbacks += "release"
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(libs.coroutines)
    implementation(libs.exifinterface)
    testImplementation(libs.junit)
}

abstract class SyntheticAssetsTask : DefaultTask() {
    @get:InputDirectory
    abstract val inputDirectory: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun copyAssets() {
        val target = outputDirectory.get().asFile.resolve("demo-media")
        check(target.mkdirs() || target.isDirectory)
        for (name in listOf("landscape.mp4", "portrait.webm")) {
            inputDirectory.get().asFile.resolve(name).copyTo(target.resolve(name), overwrite = true)
        }
    }
}

val prepareSyntheticAssets = tasks.register<SyntheticAssetsTask>("prepareSyntheticAssets") {
    inputDirectory.set(rootProject.layout.projectDirectory.dir("../tools/demo-media/fixtures"))
    outputDirectory.set(layout.buildDirectory.dir("generated/syntheticAssets"))
}

androidComponents {
    onVariants { variant ->
        if (variant.name in listOf("debug", "benchmarkRelease", "nonMinifiedRelease")) {
            variant.sources.kotlin?.addStaticSourceDirectory("src/synthetic/kotlin")
            variant.sources.kotlin?.addStaticSourceDirectory("src/syntheticCatalog/kotlin")
            variant.sources.assets?.addGeneratedSourceDirectory(prepareSyntheticAssets) { it.outputDirectory }
        }
    }
}
