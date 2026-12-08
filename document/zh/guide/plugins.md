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

插件项目应用打包插件：

```kotlin
plugins {
    alias(libs.plugins.tri.plugin)
}
```

它会根据 KSP schema 生成 TypeScript 客户端、构建 npm 包，并提供 `npmPackage` 生成 tarball。
Maven 发布由 Vanniktech 插件独立配置。

## 内置插件

- [文件系统](/zh/guide/fs) — 基于 FileKit 的路径、元数据、二进制/文本 IO 和选择器
- [剪贴板](/zh/guide/clipboard) — 纯文本系统剪贴板
- [深度链接](/zh/guide/deep-linking) — 接收链接、冷启动回放和事件
- [打开器](/zh/guide/opener) — 浏览器、应用内浏览器、邮件、地图、电话、短信和应用提示
- [通知](/zh/guide/notification) — 原生本地通知与权限处理

npm 包：

```bash
npm install tri-plugin-fs
npm install tri-plugin-clipboard
npm install tri-plugin-deep-linking
npm install tri-plugin-opener
npm install tri-plugin-notification
```
