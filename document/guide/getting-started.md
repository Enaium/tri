---
title: Getting Started
description: Create a Tri application and run it on your first platform.
---

# Getting Started

## Requirements

- JDK 25
- Android SDK with compileSdk 37 for Android builds
- Xcode for iOS builds
- Node.js and npm for the frontend

## Project layout

A typical application has a shared app module and a separate API module:

```text
my-app/
├─ api/                  # @TriApi declarations and DTOs
├─ app/
│  ├─ src/commonMain/kotlin
│  ├─ src/commonMain/vue
│  └─ src/androidMain
├─ androidApp/
└─ iosApp/
```

Keeping API declarations out of the module that embeds frontend resources avoids a
KSP/embed-resource task cycle.

## Gradle setup

Apply the Kotlin Multiplatform, KSP, embed-resource, and Tri plugins. The current release is
`0.1.0`.

```kotlin
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.ksp)
    alias(libs.plugins.embedresource)
    alias(libs.plugins.tri)
}
```

Configure the frontend and API module:

```kotlin
tri {
    generateTypesFrom(projects.myApp.api)
    frontend {
        directory.set(layout.projectDirectory.dir("src/commonMain/vue"))
        distDirectory.set(layout.projectDirectory.dir("src/commonMain/resources"))
        typescriptFile.set(
            layout.projectDirectory.file("src/commonMain/vue/src/tri/generated.ts")
        )
        packageManager.set("npm")
    }
}
```

Add the API module, Tri runtime, and platform artifacts to the app module. On Android add
`tri-android`; on iOS add `tri-ios`; on desktop add `tri-desktop`.

## Declare an API

```kotlin
@TriApi
public interface AppApi {
    public suspend fun hello(name: String): Greeting
}

@Serializable
public data class Greeting(
    public val message: String,
    public val platform: String,
)
```

KSP generates the adapter and the TypeScript client during the build.

## Run the example

From the repository root:

```bash
./gradlew :examples:basic:app:jvmRun
./gradlew :examples:basic:androidApp:assembleDebug
```

On macOS, build the native desktop executable:

```bash
./gradlew :examples:basic:app:linkDebugExecutableMacosArm64
./gradlew :examples:basic:app:linkDebugExecutableMacosX64
```

See the [`examples/basic`](https://github.com/Enaium/tri/tree/main/examples/basic) and
[`examples/todo`](https://github.com/Enaium/tri/tree/main/examples/todo) projects for complete
Vue and React applications.
