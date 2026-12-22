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
        // Legacy Xposed API 82 is hosted at the official repository root.
        maven("https://api.xposed.info/")
    }
}

rootProject.name = "FeiniuNasHook"
include(":app")
