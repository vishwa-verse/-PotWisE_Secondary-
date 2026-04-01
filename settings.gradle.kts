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
        google()        // 🔥 REQUIRED FOR FIREBASE
        mavenCentral()
    }
}

rootProject.name = "PotWisE"
include(":app")