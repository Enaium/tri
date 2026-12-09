---
title: 插件
description: 使用类型安全 Kotlin API、Maven 包和 npm 客户端扩展 Tri。
---

# 插件

插件把可选原生能力封装为 Kotlin API、Maven 包和对应的 npm 客户端。

## Kotlin API

```kotlin
@TriApi(name = "clipboard", rpcPrefix = "plugin.clipboard")
public interface ClipboardApi {
    public suspend fun readText(): String?
    public suspend fun writeText(text: String)
    public suspend fun hasText(): Boolean
}
```

实现在 `TriPlugin.install` 中注册生成的适配器：

```kotlin
runtime.plugins.install(ClipboardPlugin())
```

`TriPluginContext` 会为普通 `rpc` 处理器添加命名空间，并在 handle 关闭时清理插件注册。

## 打包

插件项目应用同一个 Tri Gradle 插件来完成 npm 打包：

```kotlin
plugins {
    id("cn.enaium.tri") version "<version>"
}
```

它会根据 KSP schema 生成 TypeScript 客户端、构建 npm 包，并提供 `npmPackage` 生成 tarball。
Maven 发布由 Vanniktech 插件独立配置。

## 官方插件

- [文件系统](/zh/guide/fs) ❌ 基于 FileKit 的路径、元数据、二进制/文本 IO 和选择器
- [剪贴板](/zh/guide/clipboard) ❌ 纯文本系统剪贴板
- [深度链接](/zh/guide/deep-linking) ❌ 接收链接、冷启动回放和事件
- [打开器](/zh/guide/opener) ❌ 浏览器、应用内浏览器、邮件、地图、电话、短信和应用提示
- [通知](/zh/guide/notification) ❌ 原生本地通知与权限处理

每个官方插件都包含两个独立发布物：Maven Central 上的 Kotlin 运行时包，以及 npm 上的
TypeScript 客户端。插件版本独立于框架版本；使用下表中的坐标。Kotlin 源集添加 Maven
坐标，前端安装对应的 npm 包。各插件页面的 Maven Central 和 npm 徽标会自动读取最新发布版本。

| 插件 | Maven 坐标 | npm 包 |
| --- | --- | --- |
| fs | `cn.enaium.tri:tri-plugin-fs:<version>` | @enaium/tri-plugin-fs |
| clipboard | `cn.enaium.tri:tri-plugin-clipboard:<version>` | @enaium/tri-plugin-clipboard |
| deep-linking | `cn.enaium.tri:tri-plugin-deep-linking:<version>` | @enaium/tri-plugin-deep-linking |
| opener | `cn.enaium.tri:tri-plugin-opener:<version>` | @enaium/tri-plugin-opener |
| notification | `cn.enaium.tri:tri-plugin-notification:<version>` | @enaium/tri-plugin-notification |

```bash
npm install @enaium/tri-plugin-fs
npm install @enaium/tri-plugin-clipboard
npm install @enaium/tri-plugin-deep-linking
npm install @enaium/tri-plugin-opener
npm install @enaium/tri-plugin-notification
```

## 平台支持

Maven 构件按下列 Kotlin target 发布；npm 客户端与平台无关。

| 平台 | 架构 | fs | clipboard | deep-linking | opener | notification |
| --- | --- | --- | --- | --- | --- | --- |
| JVM 桌面（Windows/macOS/Linux） | JVM 25 | ✅ | ✅ | ✅ | ✅ | ✅ |
| Android | ABI 由应用决定 | ✅ | ✅ | ✅ | ✅ | ✅ |
| iOS 真机 | arm64 | ✅ | ✅ | ✅ | ✅ | ✅ |
| iOS 模拟器 | arm64 | ✅ | ✅ | ✅ | ✅ | ✅ |
| macOS | arm64 | ✅ | ✅ | ✅ | ✅ | ✅ |
| macOS | x64 | ❌ | ✅ | ✅ | ✅ | ✅ |
| Linux | x64 | ✅ | ✅ | ✅ | ✅ | ✅ |
| Linux | arm64 | ✅ | ✅ | ✅ | ✅ | ✅ |
| Windows 原生 | x64（MinGW） | ✅ | ✅ | ✅ | ✅ | ✅ |

- Android 构件要求 minSdk 24。
- iOS 支持 arm64 真机和 arm64 模拟器；不发布 x64 模拟器目标。
- `fs` 不发布 macOS x64，因为 FileKit 0.17.1 没有 macOS x64 构件。
