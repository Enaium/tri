---
title: Gradle 插件
description: 前端构建、TypeScript 生成和插件打包任务。
---

# Gradle 插件

`cn.enaium.tri` 插件负责协调前端构建、TypeScript 生成、资源嵌入、桌面打包和插件 npm
打包。插件发布在 Maven Central，并独立于框架运行时版本。

## 依赖

[![Maven Central](https://img.shields.io/maven-central/v/cn.enaium.tri/tri-gradle-plugin?label=Maven%20Central)](https://central.sonatype.com/artifact/cn.enaium.tri/tri-gradle-plugin)

Gradle 插件 ID：`cn.enaium.tri`

Maven 坐标：`cn.enaium.tri:tri-gradle-plugin:<version>`

将 `<version>` 替换为徽标中的最新版本。

## 应用插件

```kotlin
plugins {
    id("cn.enaium.tri") version "<version>"
}
```

使用前端资源嵌入时，同时应用 embed-resource 插件：

```kotlin
plugins {
    id("cn.enaium.embedresource") version "1.1.1"
}
```

## 配置

`generateTypesFrom` 接收 Gradle 项目路径，例如 `":my-app:api"`。API 模块需要应用 KSP 并依赖
`cn.enaium.tri:tri-ksp:0.1.0`。

```kotlin
tri {
    generateTypesFrom(":my-app:api")
    frontend {
        directory.set(layout.projectDirectory.dir("src/commonMain/vue"))
        distDirectory.set(layout.projectDirectory.dir("src/commonMain/resources"))
        typescriptFile.set(
            layout.projectDirectory.file("src/commonMain/vue/src/tri/generated.ts")
        )
        packageManager.set("npm") // npm、pnpm、yarn、bun
        installDependencies.set(true)
    }
}
```

## 任务

| 任务 | 作用 |
| --- | --- |
| `triInstallFrontend` | 安装前端依赖 |
| `generateTriTypeScript` | 合并 KSP schema 并生成 TypeScript |
| `triBuildFrontend` | 将前端构建到配置的 dist 目录 |
| `embedResources` | 通过 `cn.enaium.embedresource` 嵌入构建产物 |

`ProcessResources` 和 `embedResources` 会排在前端构建之后。

## 桌面打包

统一配置包元数据；默认值来自 Gradle 项目：

```kotlin
tri {
    packaging {
        appName.set("Tri App")
        appId.set("com.example.tri")
        version.set("1.0.0")
        vendor.set("Example")
        description.set("一个 Tri 桌面应用")
        // 图标默认使用插件内置的 Tri logo；可通过 icon.set(...) 覆盖
        // mainClass.set("com.example.MainKt") // 通常从 jvmRun 读取
    }
}
```

打包任务只在对应的宿主系统上注册。也提供带目标后缀的任务，例如
`triPackageDmgMacosArm64`；`triPackage` 会构建当前宿主可用的全部安装包。

| 任务 | 宿主 | 作用 |
| --- | --- | --- |
| `triDistZip` | 任意 | 从 `jvmJar` 和 `jvmRuntimeClasspath` 生成 JVM 分发 zip |
| `triPackageDmg` | macOS | 包含 `.app` 的压缩 `.dmg` |
| `triPackagePkg` | macOS | `.app` 的组件式 `.pkg` 安装包 |
| `triPackageMsi` | Windows | WiX Toolset v3 `.msi` 安装包 |
| `triPackageDeb` | Linux | Debian `.deb` |
| `triPackageRpm` | Linux | RPM |
| `triPackageFlatpak` | Linux | Flatpak bundle |
| `triPackageAppImage` | Linux | AppImage |
| `triPackage` | 任意 | JVM 分发包及当前宿主可用的安装包 |

打包依赖宿主的原生工具链：

- macOS：`hdiutil`、`pkgbuild`
- Windows：`PATH` 中的 WiX Toolset v3 `candle.exe` 和 `light.exe`
- Linux：`dpkg-deb`、`rpmbuild`、`flatpak-builder`/`flatpak`、`appimagetool`

默认输出到 `build/tri/packages`，可以通过 `packaging.outputDirectory` 修改。原生安装包文件名包含目标架构，例如 `app-1.0.0-arm64.dmg`。
图标默认使用插件内置的 Tri logo，可通过 `packaging.icon` 覆盖。图标在 macOS 上支持 `.icns`、`.png` 或 `.svg`，Windows 支持 `.ico`、`.png` 或 `.svg`，
Linux 支持 `.png` 或 `.svg`。macOS 会先将 SVG 栅格化，再居中放到带留白的透明 1024x1024 画布，最后转换为 ICNS。
AppImage 会将默认 SVG 转为 PNG；自定义 AppImage 图标必须是 `.png` 或 `.svg`。

纯 JVM 项目可以应用 Gradle 的 `application` 插件，此时 `triDistZip` 直接委托给
`distZip`。Kotlin Multiplatform 项目不能与 `application` 插件同时应用，因此 Tri 使用 JVM
target 的 `jvmJar` 和 `jvmRuntimeClasspath` 构建等价的分发包。

## 插件打包

同一个 `cn.enaium.tri` 插件也注册 npm 打包任务，通过主扩展配置：

```kotlin
tri {
    npm {
        // 必填：你发布到 npm 的公开包名。
        packageName.set("@your-scope/your-tri-plugin")
        description.set("TypeScript client for your Tri plugin")

        // 可选；不配置时 package.json 不包含 repository 字段。
        repositoryUrl.set("https://github.com/you/your-tri-plugin.git")

        // 以下为默认值示例。
        readmeFile.set(layout.projectDirectory.file("README.md"))
        // npmDirectory.set(layout.buildDirectory.dir("tri/npm"))
        // kspSchema.set(layout.buildDirectory.file("..."))
        // npmExecutable.set("npm")
    }
}
```

`generatePluginNpm` 会把完整的 npm 包生成到 `build/tri/npm`，包括 `package.json`、
`tsconfig.json`、`src/index.ts`、生成的 `src/generated.ts`、临时 `schema.json`，以及从插件模块
根目录 `README.md` 复制的 README。它提供 `generatePluginNpm`、`npmInstall`、`npmBuild`、
`npmPackage` 和 `publishNpm`。
`publishNpm` 从 `~/.gradle/gradle.properties` 或 `-Pnpm.publish.key=...` 读取 token，并执行
`npm publish --access public --tag latest`。官方插件版本和 Gradle 插件版本均独立于框架版本。
