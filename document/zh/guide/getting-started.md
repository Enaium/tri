---
title: 快速开始
description: 创建一个 Tri 应用并在第一个平台上运行。
---

# 快速开始

## 环境要求

- JDK 25
- Android SDK，Android 构建使用 compileSdk 37
- Xcode，用于 iOS 构建
- Node.js 和 npm，用于前端构建

## 项目结构

一个典型应用由一个共享 app 模块和一个独立 API 模块组成：

```text
my-app/
├─ api/                  # @TriApi 声明与 DTO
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

API 声明不要放在应用了 embed-resource 插件的模块中，避免 KSP 与资源嵌入产生任务循环。API
模块存放接口和可序列化 DTO；app 模块负责实现、加载前端并注册生成的适配器。

## 仓库配置

Tri 的发布物位于 Maven Central。在 `settings.gradle.kts` 中添加仓库：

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

## Gradle 插件

当前框架版本为 `0.1.0`。Gradle 插件独立版本化，当前版本为 `0.1.0`。直接声明插件和版本，不需要先建立 version catalog：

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

`cn.enaium.tri` 是 Tri Gradle 插件，Maven 坐标为
`cn.enaium.tri:tri-gradle-plugin:0.1.0`；Gradle 通过 plugin marker 和 Maven Central 解析。
相关插件如下：

| 插件 ID | Maven 坐标 | 用途 |
| --- | --- | --- |
| `cn.enaium.tri` | `cn.enaium.tri:tri-gradle-plugin:0.1.0` | 前端构建、TypeScript 生成、资源嵌入和打包任务 |
| `cn.enaium.tri.plugin` | `cn.enaium.tri:tri-gradle-plugin:0.1.0` | Tri 插件项目的 npm 打包 |
| `cn.enaium.embedresource` | `cn.enaium:embed-resource-gradle-plugin:1.1.1` | 将前端资源嵌入 Kotlin 代码 |
| `com.google.devtools.ksp` | `com.google.devtools.ksp:symbol-processing-gradle-plugin:2.3.15` | 生成 Tri 适配器与 schema |
| `com.android.kotlin.multiplatform.library` | `com.android.tools.build:gradle:9.5.3` | Android KMP 目标 |

## 运行时依赖

只添加应用实际使用的目标依赖。公共运行时始终需要：

| 依赖 | Maven 坐标 | 放置位置 |
| --- | --- | --- |
| 注解 | `cn.enaium.tri:tri-annotations:0.1.0` | API 模块 |
| 公共运行时 | `cn.enaium.tri:tri-core:0.1.0` | API 模块与 app 模块 |
| KSP 处理器 | `cn.enaium.tri:tri-ksp:0.1.0` | API 模块的 KSP 配置 |
| 桌面运行时 | `cn.enaium.tri:tri-desktop:0.1.0` | JVM 与 Kotlin/Native 桌面源集 |
| Android 运行时 | `cn.enaium.tri:tri-android:0.1.0` | `androidMain` |
| iOS 运行时 | `cn.enaium.tri:tri-ios:0.1.0` | `iosMain` |

如果 API 包含可序列化 DTO，在 API 模块添加
`org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0` 并应用序列化插件。

## API 模块

API 模块使用显式依赖，并为每个目标添加一个 KSP processor 配置：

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

声明 `macosArm64`、`macosX64`、`linuxX64`、`linuxArm64`、`mingwX64` 时，也分别添加
`kspMacosArm64`、`kspMacosX64`、`kspLinuxX64`、`kspLinuxArm64`、`kspMingwX64`。配置名规则为
`ksp<TargetName>`。

声明带类型的 API：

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

## App 模块

App 模块应用 Tri 插件，负责前端、嵌入资源与平台实现：

```kotlin
plugins {
    id("cn.enaium.embedresource") version "1.1.1"
    id("cn.enaium.tri") version "0.1.0"
}
```

配置前端构建，并通过 Gradle 项目路径而不是 catalog accessor 指向 API 模块：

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

将运行时依赖加入对应源集：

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

Kotlin/Native 桌面目标也要把 `tri-desktop` 加入各自的源集，例如 `macosArm64Main`、
`linuxX64Main` 或 `mingwX64Main`。API 声明保留在 API 模块，app 模块只注册生成的适配器。

## 运行应用

在仓库根目录可以使用示例任务启动应用：

```bash
./gradlew :examples:basic:app:jvmRun
./gradlew :examples:basic:androidApp:assembleDebug
```

macOS 原生桌面可执行文件：

```bash
./gradlew :examples:basic:app:linkDebugExecutableMacosArm64
./gradlew :examples:basic:app:linkDebugExecutableMacosX64
```

完整 Vue 和 React 示例见
[`examples/basic`](https://github.com/Enaium/tri/tree/main/examples/basic) 与
[`examples/todo`](https://github.com/Enaium/tri/tree/main/examples/todo)。最小化的 JVM/原生桌面、
Android 和 iOS 示例见
[`examples/tiny`](https://github.com/Enaium/tri/tree/main/examples/tiny)。
