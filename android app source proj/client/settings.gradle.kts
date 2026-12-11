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

rootProject.name = "GamalTankCalc"

include(
    ":core:common",
    ":core:units",
    ":core:geometry-model",
    ":core:validation",
    ":core:calculation-engine",
    ":core:reporting-model",
    ":core:database",
    ":core:design-system",
    ":core:auth",
    ":data:repositories",
    ":app"
)
