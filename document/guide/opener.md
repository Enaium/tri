---
title: Opener Plugin
description: Open URLs and native apps from Tri.
---

# Opener Plugin

The `opener` plugin exposes URL handling from `io.github.mobilebytelabs:cmp-open-url`. Use it for
web links, email, maps, phone calls, SMS, and platform-specific app hints.

## Dependencies

[![Maven Central](https://img.shields.io/maven-central/v/cn.enaium.tri/tri-plugin-opener?label=Maven%20Central)](https://central.sonatype.com/artifact/cn.enaium.tri/tri-plugin-opener)
[![npm](https://img.shields.io/npm/v/@enaium/tri-plugin-opener?label=npm)](https://www.npmjs.com/package/@enaium/tri-plugin-opener)

Kotlin runtime artifact (replace `<version>` with the badge version):

```kotlin
commonMain.dependencies {
    implementation("cn.enaium.tri:tri-plugin-opener:<version>")
}
```

npm client:

```bash
npm install @enaium/tri-plugin-opener
```

## Supported platforms

| Platform | Architecture | Supported |
| --- | --- | --- |
| JVM desktop (Windows/macOS/Linux) | JVM 25 | ✅ |
| Android | ABI selected by the app | ✅ |
| iOS device | arm64 | ✅ |
| iOS simulator | arm64 | ✅ |
| macOS | arm64 | ✅ |
| macOS | x64 | ✅ |
| Linux | x64 | ✅ |
| Linux | arm64 | ✅ |
| Windows native | x64 | ✅ |

Android requires minSdk 24. iOS supports arm64 devices and arm64 simulators only.

## Install in the runtime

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

| Method | Result |
| --- | --- |
| `openUrl(url)` | opens with the platform default handler |
| `openInBrowser(url)` | opens a browser specifically |
| `openInApp(url)` | opens Custom Tabs or SFSafariViewController where available |
| `openWithApp(url, hint?, packageName?)` | returns a result for the requested app category |
| `canOpen(url)` | checks whether a handler exists without opening it |

`openWithApp` returns:

```ts
type OpenerStatus = "SUCCESS" | "NO_HANDLER" | "ERROR";

interface OpenerResult {
  status: OpenerStatus;
  message?: string | null;
}
```

`OpenerAppHint` values are `DEFAULT`, `BROWSER`, `EMAIL`, `MAPS`, `PHONE`, `SMS`, and `CUSTOM`.
`CUSTOM` requires `packageName` and is Android-only; other platforms fall back to the default
handler.

## Platform notes

- Android uses an auto-initializing ContentProvider, Custom Tabs, and `Intent.ACTION_*` for hints.
- iOS uses `UIApplication.openURL` and `SFSafariViewController`. The plugin dispatches these calls
  to the main thread.
- Desktop uses `Desktop.browse`, `NSWorkspace`, or `xdg-open` depending on the target.
- Invalid or blank URLs are rejected with the `INVALID_ARGUMENTS` RPC error.
