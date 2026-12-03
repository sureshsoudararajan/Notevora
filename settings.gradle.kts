pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Notevora"

include(":app")
include(":core")
include(":core-security")
include(":core-database")
include(":core-ui")
include(":core-audio")
include(":core-speech")
include(":data")
include(":domain")
include(":feature-notes")
include(":feature-editor")
include(":feature-voice")
include(":feature-transcription")
include(":feature-handwriting")
include(":feature-ocr")
include(":feature-search")
include(":feature-backup")
include(":feature-security")
include(":feature-settings")
