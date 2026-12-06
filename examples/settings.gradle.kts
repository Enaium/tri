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

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

include(
    ":basic:api",
    ":basic:app",
    ":basic:androidApp",
    ":todo:api",
    ":todo:app",
    ":todo:androidApp",
)
