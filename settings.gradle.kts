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
        // Stable mirror for Maven Central when shared CI addresses are rate limited.
        maven("https://maven.aliyun.com/repository/central") {
            content { includeGroupByRegex("junit(:.*)?|org\\.hamcrest(:.*)?") }
        }
        // Legacy Xposed API 82 is hosted at the official repository root.
        maven("https://api.xposed.info/")
    }
}

rootProject.name = "FeiniuNasHook"
include(":app")
