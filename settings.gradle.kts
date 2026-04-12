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

rootProject.name = "BarRa"

include(":app")
include(":core:model")
include(":core:sensor")
include(":core:math")
include(":core:database")
include(":core:repository")
include(":core:datastore")
include(":network")
include(":feature:home")
include(":feature:rope")
include(":feature:log")
include(":feature:settings")
