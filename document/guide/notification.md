---
title: Notification Plugin
description: Send native system notifications from Tri.
---

# Notification Plugin

The `notification` plugin sends local notifications through the operating system's notification
centre. It targets JVM, Android, macOS arm64/x64, Linux x64/arm64, MinGW x64, and iOS device/simulator
targets.

## Dependencies

Kotlin runtime artifact:

```kotlin
commonMain.dependencies {
    implementation("cn.enaium.tri:tri-plugin-notification:0.1.0")
}
```

npm client:

```bash
npm install @enaium/tri-plugin-notification
```

## Install in the runtime

```kotlin
runtime.plugins.install(NotificationPlugin())
```

Install the plugin before `TriRuntime.start`. On Android, `TriAndroidActivity` supplies the
Activity needed for the Android 13+ permission prompt.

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
    title: "Build finished",
    body: "All targets compiled successfully.",
  });
}
```

| Method | Result |
| --- | --- |
| `isPermissionGranted()` | whether the OS notification permission is granted; desktop returns true |
| `requestPermission()` | `"GRANTED"`, `"DENIED"`, or `"DEFAULT"` |
| `sendNotification(options)` | posts the notification; `options.title` is required |

`NotificationOptions` contains `title` and an optional `body`. Blank titles are rejected with
`INVALID_ARGUMENTS`. Missing permission raises `NOTIFICATION_PERMISSION_DENIED`; a missing native
backend raises `NOTIFICATION_UNAVAILABLE`.

## Platform notes

- **Android**: declares `POST_NOTIFICATIONS` and requests it through the Activity result API on
  Android 13+. Notifications use a `tri.notifications` channel and open the launcher Activity when
  tapped.
- **iOS**: uses `UNUserNotificationCenter`, requests alert/sound/badge permission, and installs a
  foreground presentation delegate so notifications remain visible while the app is active.
- **macOS**: uses the system Notification Center. Unbundled debug executables use `osascript`; the
  notification is attributed to Script Editor until the app is packaged.
- **Linux**: requires `notify-send` from `libnotify-bin`.
- **Windows**: uses a PowerShell toast through the Windows notification API.
- **JVM desktop**: macOS and Linux invoke the same notification commands; Windows uses the AWT
  system tray.
