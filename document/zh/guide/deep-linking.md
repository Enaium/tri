---
title: 深度链接插件
description: 在 Tri 中接收、解析和回放深度链接。
---

# 深度链接插件

`deep-linking` 插件把收到的 URI 链接暴露给 JavaScript，并以事件形式发送。底层使用
`io.github.mobilebytelabs:cmp-deep-link`。

## 依赖

[![Maven Central](https://img.shields.io/maven-central/v/cn.enaium.tri/tri-plugin-deep-linking?label=Maven%20Central)](https://central.sonatype.com/artifact/cn.enaium.tri/tri-plugin-deep-linking)
[![npm](https://img.shields.io/npm/v/@enaium/tri-plugin-deep-linking?label=npm)](https://www.npmjs.com/package/@enaium/tri-plugin-deep-linking)

Kotlin 运行时 Maven 坐标（将 `<version>` 替换为徽标中的最新版本）：

```kotlin
commonMain.dependencies {
    implementation("cn.enaium.tri:tri-plugin-deep-linking:<version>")
}
```

npm 客户端：

```bash
npm install @enaium/tri-plugin-deep-linking
```

## 支持的平台

| 平台 | 架构 | 支持 |
| --- | --- | --- |
| JVM 桌面（Windows/macOS/Linux） | JVM 25 | ✅ |
| Android | ABI 由应用决定 | ✅ |
| iOS 真机 | arm64 | ✅ |
| iOS 模拟器 | arm64 | ✅ |
| macOS | arm64 | ✅ |
| macOS | x64 | ✅ |
| Linux | x64 | ✅ |
| Linux | arm64 | ✅ |
| Windows 原生 | x64 | ✅ |

Android 要求 minSdk 24。iOS 仅支持 arm64 真机和 arm64 模拟器。

## 运行时安装

```kotlin
runtime.plugins.install(DeepLinkingPlugin())
```

Android 通过 cmp-deep-link 的 ContentProvider 和 `ComponentActivity` 生命周期回调自动接收
链接。其他平台在各自的入口转发链接：

```kotlin
// 桌面端：main(args)
DeepLinkHandler.handleLaunchArgs(args)
```

```swift
// iOS：AppDelegate 或 SwiftUI .onOpenURL
DeepLinkAppleHelper.shared.handleUrl(url: url.absoluteString)
```

应用已经拿到 URI 时，也可以直接从 JavaScript 调用 `handle(uri)`。

## API

```ts
import { clear, handle, lastLink, onDeepLink } from "@enaium/tri-plugin-deep-linking";

const unsubscribe = onDeepLink((link) => {
  console.log(link.scheme, link.host, link.path, link.queryParams);
});

// 冷启动：链接可能在 WebView 就绪前到达。
console.log(await lastLink());

// 手动接收或回放。
await handle("myapp://product/42?ref=banner");
await clear();
unsubscribe();
```

| 方法 | 结果 |
| --- | --- |
| `handle(uri)` | 解析 URI 并发布 |
| `lastLink()` | 最近一次链接，包括冷启动链接 |
| `clear()` | 清除最近一次链接 |

每条链接还会以 `plugin.deep-linking.link` 事件发送。插件安装时会回放最近一次链接，避免
WebView 连接前到达的链接丢失。

`DeepLinkInfo` 包含 `raw`、`scheme`、`host`、`path`、`pathSegments`、`queryParams`、`fragment`
以及 ISO-8601 格式的 `timestamp`。

## 平台配置

- **Android** — 在应用 manifest 中声明 scheme 或 host 的 intent filter。
  `TriAndroidActivity` 是 `ComponentActivity`，cmp-deep-link 会自动挂载生命周期回调。
- **iOS** — 在 `application(_:open:options:)`、SwiftUI `.onOpenURL` 或 Universal Link 回调中
  转发 URL。
- **JVM 与 Kotlin/Native 桌面端** — 启动时调用 `handleLaunchArgs(args)`，并在打包应用中配置
  操作系统的链接关联。
- **从 JavaScript 发起** — 直接调用 `handle(uri)`，不需要操作系统配置。
