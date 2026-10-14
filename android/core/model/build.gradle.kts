plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(21)
    sourceSets.test {
        kotlin.srcDir(rootProject.file("core/media/src/syntheticCatalog/kotlin"))
    }
}

dependencies {
    testImplementation(libs.junit)
}
