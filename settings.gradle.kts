pluginManagement {
    repositories {
        google()
        gradlePluginPortal()
        // Maven Central istek sınırına takılınca ayna devreye girer.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}

rootProject.name = "yanlisdefteri"

include(":core", ":imaging", ":data", ":app")
