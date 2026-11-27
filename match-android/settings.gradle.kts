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
        exclusiveContent {
            forRepository { mavenLocal() }
            filter { includeGroup("org.tasktelemetry") }
        }
        google()
        mavenCentral()
    }
}

rootProject.name = "match-android"
include(":app")
