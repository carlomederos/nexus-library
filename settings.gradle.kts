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

rootProject.name = "NexusLibrary"

include(":app")
include(":core:model")
include(":core:designsystem")
include(":core:database")
include(":core:data")
include(":core:network")
include(":scanner:android")
include(":scanner:roms")
include(":launcher")
include(":booster")
