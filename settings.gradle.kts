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

rootProject.name = "sprout"

include(":app")
include(":core:model")
include(":core:data")
include(":core:packs")
include(":core:charts")
include(":core:exchange")
include(":core:sync")
include(":core:design")
