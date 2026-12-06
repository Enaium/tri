pluginManagement {
    repositories {
        mavenLocal()
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenLocal()
        google()
        mavenCentral()
    }
}

rootProject.name = "tri-examples"

include(
    ":basic:api",
    ":basic:app",
    ":basic:androidApp",
    ":todo:api",
    ":todo:app",
    ":todo:androidApp",
)
