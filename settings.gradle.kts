pluginManagement {
    repositories {
        google()
        maven { url = uri("https://repo.maven.apache.org/maven2") }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven { url = uri("https://repo.maven.apache.org/maven2") }
        mavenCentral()
    }
}

rootProject.name = "QALStudio"
include(":app")
