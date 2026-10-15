plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.compose) apply false
    alias(libs.plugins.baselineprofile) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
}

tasks.wrapper {
    gradleVersion = libs.versions.gradle.get()
    distributionType = Wrapper.DistributionType.BIN
}

val moduleDependencies = mapOf(
    ":app" to setOf(":core:model", ":core:data", ":core:media", ":core:files", ":core:transfer", ":core:designsystem"),
    ":core:model" to emptySet(),
    ":core:data" to setOf(":core:model"),
    ":core:media" to setOf(":core:model"),
    ":core:files" to setOf(":core:data", ":core:media", ":core:model"),
    ":core:transfer" to setOf(":core:data", ":core:model"),
    ":core:designsystem" to setOf(":core:model"),
    ":benchmark" to setOf(":app"),
)

tasks.register("verifyModuleBoundaries") {
    group = "verification"
    doLast {
        subprojects.forEach { module ->
            module.configurations.forEach { configuration ->
                configuration.dependencies.withType<ProjectDependency>().forEach { dependency ->
                    val profileGenerator = module.path == ":app" && dependency.path == ":benchmark" &&
                        configuration.name.contains("baselineProfile", ignoreCase = true)
                    val testedModule = dependency.path == module.path && configuration.name.contains("Test")
                    check(dependency.path in moduleDependencies.getValue(module.path) || profileGenerator || testedModule) {
                        "Forbidden module dependency: ${module.path} -> ${dependency.path} (${configuration.name})"
                    }
                }
            }
        }
    }
}
