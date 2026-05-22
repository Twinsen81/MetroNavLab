pluginManagement {
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
        google()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "metronavlab"
include(":app", ":core:design", ":core:navigation", ":core:network", ":core:ui", ":feature:pokedex:api", ":feature:pokedex:impl", ":feature:moves:api", ":feature:moves:impl", ":feature:types:api", ":feature:types:impl", ":feature:evolution:api", ":feature:evolution:impl", ":feature:search:api", ":feature:search:impl")
