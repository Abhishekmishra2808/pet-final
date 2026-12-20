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

rootProject.name = "manju-pets-studio"

include(":core:model")
include(":core:common")
include(":core:ui")
include(":core:firebase")
include(":core:auth")
include(":apps:customer")
include(":apps:staff")
include(":apps:admin")
