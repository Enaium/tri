---
title: 通知插件
description: 从 Tri 发送系统原生通知。
---

# 通知插件

`notification` 插件通过操作系统通知中心发送本地通知，

## 依赖

[![Maven Central](https://img.shields.io/maven-central/v/cn.enaium.tri/tri-plugin-notification?label=Maven%20Central)](https://central.sonatype.com/artifact/cn.enaium.tri/tri-plugin-notification)
[![npm](https://img.shields.io/npm/v/@enaium/tri-plugin-notification?label=npm)](https://www.npmjs.com/package/@enaium/tri-plugin-notification)

Kotlin 运行时 Maven 坐标（将 `<version>` 替换为徽标中的最新版本）：

```kotlin
commonMain.dependencies {
    implementation("cn.enaium.tri:tri-plugin-notification:<version>")
}
```

npm 客户端：

```bash
npm install @enaium/tri-plugin-notification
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
runtime.plugins.install(NotificationPlugin())
```

请在 `TriRuntime.start` 之前安装。Android 上需要由 `TriAndroidActivity` 提供 Activity，
用于 Android 13+ 的通知权限请求。

## API

```ts
import {
  isPermissionGranted,
  requestPermission,
  sendNotification,
} from "@enaium/tri-plugin-notification";

let granted = await isPermissionGranted();
if (!granted) {
  granted = (await requestPermission()) === "GRANTED";
}

if (granted) {
  await sendNotification({
    title: "构建完成",
    body: "所有目标已成功编译。",
  });
}
```

| 方法 | 结果 |
| --- | --- |
| `isPermissionGranted()` | 系统通知权限是否已授予；桌面端始终返回 true |
| `requestPermission()` | `"GRANTED"`、`"DENIED"` 或 `"DEFAULT"` |
| `sendNotification(options)` | 发送通知；`options.title` 必填 |

`NotificationOptions` 包含 `title` 和可选的 `body`。空白标题会返回 `INVALID_ARGUMENTS`；
没有权限会返回 `NOTIFICATION_PERMISSION_DENIED`；平台后端不可用会返回
`NOTIFICATION_UNAVAILABLE`。

## 平台说明

- **Android**：自动声明 `POST_NOTIFICATIONS`，Android 13+ 通过 Activity result API 请求权限。
  通知使用 `tri.notifications` channel，点击后打开启动 Activity。
- **iOS**：使用 `UNUserNotificationCenter` 请求 alert/sound/badge 权限，并安装前台展示
  delegate，让应用处于前台时也能显示通知。
- **macOS**：使用系统通知中心。未打包的调试程序通过 `osascript` 发送，因此通知来源显示为
  Script Editor；打包为应用后可使用应用自身身份。
- **Linux**：需要安装 `libnotify-bin` 提供的 `notify-send`。
- **Windows**：通过 PowerShell 调用 Windows Toast 通知 API。
- **JVM 桌面**：macOS 和 Linux 调用相同的通知命令；Windows 使用 AWT 系统托盘。
