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
    id("cn.enaium.tri.plugin") version "0.1.0"
}
```

它会根据 KSP schema 生成 TypeScript 客户端、构建 npm 包，并提供 `npmPackage` 生成 tarball。
Maven 发布由 Vanniktech 插件独立配置。

## 官方插件

- [文件系统](/zh/guide/fs) — 基于 FileKit 的路径、元数据、二进制/文本 IO 和选择器
- [剪贴板](/zh/guide/clipboard) — 纯文本系统剪贴板
- [深度链接](/zh/guide/deep-linking) — 接收链接、冷启动回放和事件
- [打开器](/zh/guide/opener) — 浏览器、应用内浏览器、邮件、地图、电话、短信和应用提示
- [通知](/zh/guide/notification) — 原生本地通知与权限处理

每个官方插件都包含两个独立发布物：Maven Central 上的 Kotlin 运行时包，以及 npm 上的
TypeScript 客户端。插件版本独立于框架版本；当前官方版本为 0.1.0。Kotlin 源集添加 Maven
坐标，前端安装对应的 npm 包。

| 插件 | Maven 坐标 | npm 包 |
| --- | --- | --- |
| fs | cn.enaium.tri:tri-plugin-fs:0.1.0 | @enaium/tri-plugin-fs |
| clipboard | cn.enaium.tri:tri-plugin-clipboard:0.1.0 | @enaium/tri-plugin-clipboard |
| deep-linking | cn.enaium.tri:tri-plugin-deep-linking:0.1.0 | @enaium/tri-plugin-deep-linking |
| opener | cn.enaium.tri:tri-plugin-opener:0.1.0 | @enaium/tri-plugin-opener |
| notification | cn.enaium.tri:tri-plugin-notification:0.1.0 | @enaium/tri-plugin-notification |

```bash
npm install @enaium/tri-plugin-fs
npm install @enaium/tri-plugin-clipboard
npm install @enaium/tri-plugin-deep-linking
npm install @enaium/tri-plugin-opener
npm install @enaium/tri-plugin-notification
```
