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
│  ├─ src/commonMain/resources
│  ├─ src/jvmMain
│  ├─ src/androidMain
│  └─ src/iosMain
├─ androidApp/
└─ iosApp/
```

Keep API declarations in a module that does not apply the embed-resource plugin. This avoids a
KSP/embed-resource task cycle. The API module contains the interfaces and serializable DTOs; the
app module implements them and serves the frontend.

## Repositories

The Tri artifacts are published to Maven Central. Add the repositories in `settings.gradle.kts`:

```kotlin
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        google()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        google()
    }
}
```

## Gradle plugins

The current framework version is `0.1.0`. The Gradle plugin is versioned independently; its
current version is `0.1.0`. Apply the plugins explicitly; no version catalog is required:

```kotlin
plugins {
    kotlin("multiplatform") version "2.4.21"
    kotlin("plugin.serialization") version "2.4.21"
    id("com.google.devtools.ksp") version "2.3.15"
    id("com.android.kotlin.multiplatform.library") version "9.5.3"
    id("cn.enaium.embedresource") version "1.1.1"
    id("cn.enaium.tri") version "0.1.0"
}
```

`cn.enaium.tri` is the Tri Gradle plugin. Its Maven artifact is
`cn.enaium.tri:tri-gradle-plugin:0.1.0`; Gradle resolves it from the plugin marker and Maven
Central. The other plugins are:

| Plugin id | Coordinate | Purpose |
| --- | --- | --- |
| `cn.enaium.tri` | `cn.enaium.tri:tri-gradle-plugin:0.1.0` | Frontend builds, TypeScript generation, resource embedding, and packaging tasks |
| `cn.enaium.tri.plugin` | `cn.enaium.tri:tri-gradle-plugin:0.1.0` | npm packaging for Tri plugin projects |
| `cn.enaium.embedresource` | `cn.enaium:embed-resource-gradle-plugin:1.1.1` | Embeds frontend resources into Kotlin code |
| `com.google.devtools.ksp` | `com.google.devtools.ksp:symbol-processing-gradle-plugin:2.3.15` | Generates Tri adapters and schemas |
| `com.android.kotlin.multiplatform.library` | `com.android.tools.build:gradle:9.5.3` | Android KMP target |

## Runtime artifacts

Add only the artifacts for the targets that the application uses. The common runtime is always
required:

| Artifact | Coordinate | Where |
| --- | --- | --- |
| Annotations | `cn.enaium.tri:tri-annotations:0.1.0` | API module |
| Core runtime | `cn.enaium.tri:tri-core:0.1.0` | API and app modules |
| KSP processor | `cn.enaium.tri:tri-ksp:0.1.0` | API module KSP configurations |
| Desktop runtime | `cn.enaium.tri:tri-desktop:0.1.0` | JVM and Kotlin/Native desktop source sets |
| Android runtime | `cn.enaium.tri:tri-android:0.1.0` | `androidMain` |
| iOS runtime | `cn.enaium.tri:tri-ios:0.1.0` | `iosMain` |

For serializable API DTOs, add `org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0` to the API
module and apply the serialization plugin.

## API module

Configure the API module with its explicit dependencies and one KSP processor configuration per
target:

```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            api("cn.enaium.tri:tri-annotations:0.1.0")
            api("cn.enaium.tri:tri-core:0.1.0")
            api("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
        }
    }
}

dependencies {
    add("kspJvm", "cn.enaium.tri:tri-ksp:0.1.0")
    add("kspAndroid", "cn.enaium.tri:tri-ksp:0.1.0")
    add("kspIosArm64", "cn.enaium.tri:tri-ksp:0.1.0")
    add("kspIosSimulatorArm64", "cn.enaium.tri:tri-ksp:0.1.0")
}
```

Add `kspMacosArm64`, `kspMacosX64`, `kspLinuxX64`, `kspLinuxArm64`, and `kspMingwX64` when those
desktop targets are declared. The exact configuration name is `ksp<TargetName>`.

Declare a typed API:

```kotlin
@TriApi(name = "app", rpcPrefix = "app")
public interface AppApi {
    public suspend fun hello(name: String): Greeting
}

@Serializable
public data class Greeting(
    public val message: String,
    public val platform: String,
)
```

## App module

The app module applies the Tri plugin and owns the frontend, embedded resources, and platform
implementations:

```kotlin
plugins {
    id("cn.enaium.embedresource") version "1.1.1"
    id("cn.enaium.tri") version "0.1.0"
}
```

Configure the frontend build and point TypeScript generation at the API module. Use the Gradle
project path, not a catalog accessor:

```kotlin
tri {
    generateTypesFrom(":api")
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

Add the runtime artifacts to the matching source sets:

```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":api"))
            implementation("cn.enaium.tri:tri-core:0.1.0")
        }
        androidMain.dependencies {
            implementation("cn.enaium.tri:tri-android:0.1.0")
        }
        iosMain.dependencies {
            implementation("cn.enaium.tri:tri-ios:0.1.0")
        }
        jvmMain.dependencies {
            implementation("cn.enaium.tri:tri-desktop:0.1.0")
        }
    }
}
```

For a Kotlin/Native desktop target, add the same `tri-desktop` dependency to that target's source
set, for example `macosArm64Main`, `linuxX64Main`, or `mingwX64Main`. Keep the API declarations in
the API module; the app module only registers their generated adapters.

## Run the application

From the repository root, the examples can be run with their tasks:

```bash
./gradlew :examples:basic:app:jvmRun
./gradlew :examples:basic:androidApp:assembleDebug
```

On macOS, build a native desktop executable with:

```bash
./gradlew :examples:basic:app:linkDebugExecutableMacosArm64
./gradlew :examples:basic:app:linkDebugExecutableMacosX64
```

See the [`examples/basic`](https://github.com/Enaium/tri/tree/main/examples/basic) and
[`examples/todo`](https://github.com/Enaium/tri/tree/main/examples/todo) projects for complete
Vue and React applications. The [`examples/tiny`](https://github.com/Enaium/tri/tree/main/examples/tiny)
project is the minimal JVM/native desktop, Android, and iOS setup.
