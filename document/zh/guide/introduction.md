---
title: 简介
description: Tri 是什么，以及 Kotlin 与 Web 层如何协作。
---

# 简介

Tri 是一个 Kotlin Multiplatform WebView 应用框架。Kotlin 负责应用逻辑和平台集成，前端负责
界面表现，通过类型安全的 RPC 桥接调用 Kotlin。

## 运行平台

| 平台 | WebView 集成 |
| --- | --- |
| 桌面 JVM | Saucer |
| macOS arm64/x64、Linux、MinGW Native | Saucer |
| Android | AndroidX WebKit |
| iOS | WKWebView |

## 留在 Kotlin 的部分

- 应用状态、持久化和系统 API
- 使用 `@TriApi` 标注的类型安全接口
- 原生窗口、Activity、ViewController 和对话框配置
- 从嵌入资源加载静态文件

## 交给前端的部分

任何 Web 技术栈都可以使用：Vue、React、Svelte、Solid，或者纯 HTML 和 JavaScript。前端
构建产物输出到 `src/commonMain/resources`，由平台适配器提供访问。

## 类型安全边界

KSP 读取 `@TriApi` 接口并生成两部分内容：

1. 注册到运行时的 Kotlin RPC 适配器。
2. 方法与参数、返回类型完全对应的 TypeScript 客户端。

```kotlin
@TriApi
public interface AppApi {
    public suspend fun hello(name: String): Greeting
}
```

```ts
import { tri } from "./tri/generated";

const greeting = await tri.app.hello("Tri");
```

## 下一步

- [快速开始](/zh/guide/getting-started)
- [了解架构](/zh/guide/architecture)
- [配置 Gradle 插件](/zh/guide/gradle-plugin)
