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
        // compileOnly only: the GeckoView Android strategy is opt-in and not a runtime dependency.
        maven("https://maven.mozilla.org/maven2")
    }
}

rootProject.name = "tri"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

// Examples are a separate build; include them as a composite so the root build and IDE can see
// them while keeping their independent plugin/dependency versions. Releases that publish a brand
// new framework or Gradle plugin version need to bootstrap the plugin first, hence the opt-out
// switch.
if (!providers.gradleProperty("tri.excludeExamples").isPresent) {
    includeBuild("examples")
}

include(
    ":tri-annotations",
    ":tri-core",
    ":tri-desktop",
    ":tri-menu-bridge",
    ":tri-android",
    ":tri-ios",
    ":tri-codegen",
    ":tri-ksp",
    ":tri-gradle-plugin",
    ":plugins:fs",
    ":plugins:clipboard",
    ":plugins:deep-linking",
    ":plugins:opener",
    ":plugins:notification",
)

