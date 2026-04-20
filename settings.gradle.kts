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
include(":core:math")
include(":core:sensor")
include(":core:database")
include(":core:datastore")
include(":core:repository")
include(":network")
include(":feature:home")
include(":feature:rope")
include(":feature:log")
include(":feature:settings")
