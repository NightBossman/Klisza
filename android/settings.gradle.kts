pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Klisza"
include(":app", ":core:model", ":core:data", ":core:media", ":core:files")
include(":core:transfer", ":core:designsystem", ":benchmark")
