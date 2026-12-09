---
title: 打开器插件
description: 从 Tri 打开 URL 和原生应用。
---

# 打开器插件

`opener` 插件基于 `io.github.mobilebytelabs:cmp-open-url`，用于打开网页、邮件、地图、电话、
短信以及平台应用提示。

## 依赖

Kotlin 运行时 Maven 坐标：

```kotlin
commonMain.dependencies {
    implementation("cn.enaium.tri:tri-plugin-opener:0.1.0")
}
```

npm 客户端：

```bash
npm install @enaium/tri-plugin-opener
```

## 运行时安装

```kotlin
runtime.plugins.install(OpenerPlugin())
```

## API

```ts
import { canOpen, openInApp, openUrl, openWithApp } from "@enaium/tri-plugin-opener";

if (await canOpen("https://example.com")) {
  await openUrl("https://example.com");
}

await openInApp("https://example.com");
await openWithApp("mailto:hello@example.com", "EMAIL");
await openWithApp("geo:37.7749,-122.4194", "MAPS");
await openWithApp("tel:+15550001234", "PHONE");
await openWithApp("https://example.com", "CUSTOM", "com.example.app");
```

| 方法 | 结果 |
| --- | --- |
| `openUrl(url)` | 使用平台默认处理器打开 |
| `openInBrowser(url)` | 强制使用浏览器打开 |
| `openInApp(url)` | 在支持时使用 Custom Tabs 或 SFSafariViewController |
| `openWithApp(url, hint?, packageName?)` | 返回指定应用类别的结果 |
| `canOpen(url)` | 检查是否存在处理器，不实际打开 |

`openWithApp` 返回：

```ts
type OpenerStatus = "SUCCESS" | "NO_HANDLER" | "ERROR";

interface OpenerResult {
  status: OpenerStatus;
  message?: string | null;
}
```

`OpenerAppHint` 可选值为 `DEFAULT`、`BROWSER`、`EMAIL`、`MAPS`、`PHONE`、`SMS`、`CUSTOM`。
`CUSTOM` 必须提供 `packageName`，仅 Android 生效；其他平台会回退到默认处理器。

## 平台说明

- Android 使用自动初始化的 ContentProvider、Custom Tabs，以及 `Intent.ACTION_*` 处理提示。
- iOS 使用 `UIApplication.openURL` 和 `SFSafariViewController`；插件会把调用派发到主线程。
- 桌面端根据目标使用 `Desktop.browse`、`NSWorkspace` 或 `xdg-open`。
- 空白或非法 URL 会返回 `INVALID_ARGUMENTS` RPC 错误。
