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

rootProject.name = "expense-tracker"
include(":app")
include(":core:common")
include(":core:database")
include(":core:designsystem")
include(":feature:transactions")
include(":feature:accounts")
include(":feature:splits")
include(":feature:investments")
include(":feature:subscriptions")
include(":feature:planning")
include(":feature:reports")
include(":feature:ai")
include(":feature:sync")
