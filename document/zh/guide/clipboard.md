---
title: 剪贴板插件
description: 读写系统剪贴板。
---

# 剪贴板插件

`clipboard` 插件暴露纯文本系统剪贴板访问。

## 依赖

[![Maven Central](https://img.shields.io/maven-central/v/cn.enaium.tri/tri-plugin-clipboard?label=Maven%20Central)](https://central.sonatype.com/artifact/cn.enaium.tri/tri-plugin-clipboard)
[![npm](https://img.shields.io/npm/v/@enaium/tri-plugin-clipboard?label=npm)](https://www.npmjs.com/package/@enaium/tri-plugin-clipboard)

Kotlin 运行时 Maven 坐标（将 `<version>` 替换为徽标中的最新版本）：

```kotlin
commonMain.dependencies {
    implementation("cn.enaium.tri:tri-plugin-clipboard:<version>")
}
```

npm 客户端：

```bash
npm install @enaium/tri-plugin-clipboard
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
runtime.plugins.install(ClipboardPlugin())
```

插件使用 `io.github.mobilebytelabs:cmp-clipboard` 的 `ClipboardManager`。该库会自行解析平台
实现，包括 Android 的 ContentProvider 自动初始化，因此不需要先附加 Activity 或平台上下文。

## API

```ts
import { hasText, readText, writeText } from "@enaium/tri-plugin-clipboard";

await writeText("Tri 很好用");
console.log(await readText());
console.log(await hasText());
```

| 方法 | 结果 |
| --- | --- |
| `readText()` | 当前文本，或 `null` |
| `writeText(text)` | 写入文本 |
| `hasText()` | 是否存在文本 |
