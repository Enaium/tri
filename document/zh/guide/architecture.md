---
title: 架构
description: Tri 如何连接 Kotlin、资源、WebView 与前端代码。
---

# 架构

Tri 分为三层：Kotlin 运行时、平台 WebView 适配器和生成的前端客户端。

## 模块

| 模块 | 职责 |
| --- | --- |
| `tri-annotations` | `@TriApi` 标记 |
| `tri-core` | 资源管理、RPC 路由、事件、桥接协议、插件管理 |
| `tri-desktop` | 基于 Saucer 的 JVM 与 Kotlin/Native 桌面适配器 |
| `tri-android` | 可插拔 Android WebView 策略（默认系统 WebView，可选 GeckoView）与 Activity 辅助类 |
| `tri-ios` | `WKURLSchemeHandler` 与 `WKScriptMessageHandler` 适配器 |
| `tri-codegen` | Schema 合并与 TypeScript 生成 |
| `tri-ksp` | 生成 Kotlin 适配器与 schema JSON |
| `tri-gradle-plugin` | 前端任务、TypeScript 生成、插件 npm 打包 |
| `plugins/fs` | 基于 FileKit 的文件系统插件 |
| `plugins/clipboard` | 基于 cmp-clipboard 的剪贴板插件 |
| `plugins/deep-linking` | 基于 cmp-deep-link 的深度链接插件 |
| `plugins/opener` | 基于 cmp-open-url 的打开器插件 |
| `plugins/notification` | 原生本地通知插件 |

## 请求流程

1. 前端调用生成的客户端方法。
2. 客户端通过桥接发送 JSON RPC 请求。
3. 平台适配器把消息转发给 `TriRuntime`。
4. RPC 路由调用已注册的 Kotlin 处理器。
5. 结果以 JSON 返回并 resolve JavaScript Promise。

事件使用同一条桥接反向传输：Kotlin 发出事件，JavaScript 监听并接收 payload。

## 资源

所有平台适配器都通过同一个资源管理器解析请求，但底层机制不同：

- 桌面端使用 Saucer 自定义 Scheme 或嵌入资源。
- Android 使用 `WebViewAssetLoader`。
- iOS 使用自定义 `WKURLSchemeHandler`。

SPA 路由会回退到 `index.html`，MIME 类型按扩展名解析，路径穿越会被拒绝。

## 原生代码仍然可定制

Tri 不会隐藏平台外壳。应用可以直接在平台源集中定制窗口、Activity、ViewController、
状态栏和对话框。
