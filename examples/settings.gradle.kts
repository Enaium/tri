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
        maven("https://maven.mozilla.org/maven2")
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
    ":tiny:app",
    ":tiny:androidApp",
)
