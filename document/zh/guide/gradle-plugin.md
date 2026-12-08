---
title: Gradle 插件
description: 前端构建、TypeScript 生成和插件打包任务。
---

# Gradle 插件

`cn.enaium.tri` 插件负责协调前端构建、TypeScript 生成和资源嵌入。

## 配置

```kotlin
tri {
    generateTypesFrom(projects.myApp.api)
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

`generateTypesFrom` 接收类型安全的项目访问器。API 模块需要应用 KSP 并依赖
`cn.enaium.tri:tri-ksp`。

## 任务

| 任务 | 作用 |
| --- | --- |
| `triInstallFrontend` | 安装前端依赖 |
| `generateTriTypeScript` | 合并 KSP schema 并生成 TypeScript |
| `triBuildFrontend` | 将前端构建到配置的 dist 目录 |
| `embedResources` | 通过 `cn.enaium.embedresource` 嵌入构建产物 |

`ProcessResources` 和 `embedResources` 会排在前端构建之后。

## 插件打包

插件使用同一个人工制品中提供的伴随插件：

```kotlin
plugins {
    alias(libs.plugins.tri.plugin)
}
```

它提供 `syncPluginSchema`、`generatePluginNpm`、`npmBuild`、`npmPackage` 和 `publishNpm`。
`publishNpm` 从 `~/.gradle/gradle.properties` 或 `-Pnpm.publish.key=...` 读取 token，并执行
`npm publish --access public --tag latest`。插件版本独立于框架版本。
