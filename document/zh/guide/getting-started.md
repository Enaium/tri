---
title: 快速开始
description: 创建 Tri 应用并在第一个平台运行。
---

# 快速开始

## 环境要求

- JDK 21
- Android 构建需要 compileSdk 37 的 Android SDK
- iOS 构建需要 Xcode
- 前端需要 Node.js 和 npm

## 项目结构

典型应用由共享应用模块和独立 API 模块组成：

```text
my-app/
├─ api/                  # @TriApi 声明与 DTO
├─ app/
│  ├─ src/commonMain/kotlin
│  ├─ src/commonMain/vue
│  └─ src/androidMain
├─ androidApp/
└─ iosApp/
```

API 声明不要放在嵌入前端资源的模块中，避免 KSP 与资源嵌入之间产生任务循环。

## Gradle 配置

应用 Kotlin Multiplatform、KSP、embed-resource 和 Tri 插件。当前版本为 `0.1.0`。

```kotlin
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.ksp)
    alias(libs.plugins.embedresource)
    alias(libs.plugins.tri)
}
```

配置前端与 API 模块：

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

应用模块需要依赖 API 模块、Tri 运行时和对应平台库。Android 使用 `tri-android`，iOS 使用
`tri-ios`，桌面使用 `tri-desktop`。

## 声明 API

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

构建时 KSP 会生成 Kotlin 适配器和 TypeScript 客户端。

## 运行示例

在仓库根目录执行：

```bash
./gradlew :examples:basic:app:jvmRun
./gradlew :examples:basic:androidApp:assembleDebug
```

在 macOS 上构建原生桌面可执行文件：

```bash
./gradlew :examples:basic:app:linkDebugExecutableMacosArm64
./gradlew :examples:basic:app:linkDebugExecutableMacosX64
```

完整 Vue 和 React 示例见
[`examples/basic`](https://github.com/Enaium/tri/tree/main/examples/basic) 与
[`examples/todo`](https://github.com/Enaium/tri/tree/main/examples/todo)。
