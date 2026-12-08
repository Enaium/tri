# Tri

<p align="center">
  <img src="logo.svg" alt="Tri logo" width="144" height="144">
</p>

Tri is a Kotlin Multiplatform WebView application framework. Write business logic and native capabilities in Kotlin, build the interface with any web frontend, and connect both through type-safe RPC and events.

## Features

- Shared Kotlin code across desktop, Android, and iOS
- Desktop support for both JVM and Kotlin/Native
- AndroidX WebKit by default on Android with an opt-in GeckoView strategy, and WKWebView on iOS
- Frontend agnostic: Tri serves built static assets from any web stack, including plain HTML/JavaScript
- Kotlin API declarations generate TypeScript clients and type definitions
- Embedded binary resources, type-safe RPC, and bidirectional events
- Native platform code remains customizable: activities, view controllers, windows, and system UI behavior stay under application control
- Native JavaScript `alert()` dialogs plus WebView history back handling on Android and iOS
- Pluggable Android WebView strategies; GeckoView is optional, compileOnly, and loaded as a WebExtension from app assets when selected
- Android examples prompt for System WebView or GeckoView at startup
- Built-in TypeScript APIs, including `tri-api/menu` and `tri-api/event`, backed by native runtime capabilities
- Native desktop menus: AppKit on macOS, Win32 on Windows, and GTK4 on Linux, for both JVM and Kotlin/Native
- Android 15 edge-to-edge support with native system insets exposed to JavaScript
- Extensible runtime plugins with namespaced RPC/events; bundled fs, clipboard, deep-linking, opener, and notification plugins cover storage and pickers, native clipboard access, incoming deep links, URL/app launching, and native notifications, with typed npm clients

## Examples

| Example | Frontend | Description |
| --- | --- | --- |
| [`examples/basic`](examples/basic) | Vue 3 | Kotlin and Vue types, RPC, and events |
| [`examples/todo`](examples/todo) | React 19 | Todo CRUD example |
| [`examples/tiny`](examples/tiny) | Vite (HTML) | Minimal JVM/native desktop, Android, and iOS example |

## Plugins

Plugins extend the runtime with typed npm clients and Maven artifacts. Declare an API interface
with `@TriApi`, implement it in Kotlin, and KSP generates both the native adapter and TypeScript
surface. Applying `alias(libs.plugins.tri.plugin)` adds the npm schema, generation, build, and pack
tasks from the Tri Gradle plugin.

```ts
import { readText, writeText } from "tri-plugin-clipboard";
import { openDirectoryPicker, walk } from "tri-plugin-fs";
import { handle, lastLink, onDeepLink } from "tri-plugin-deep-linking";
import { openUrl } from "tri-plugin-opener";
import { sendNotification } from "tri-plugin-notification";

await writeText("hello");
const root = await openDirectoryPicker();
if (root) console.log(await walk("", null, root.id));

onDeepLink((link) => console.log(link.raw));
await handle("myapp://product/42");
console.log(await lastLink());
await openUrl("https://github.com/Enaium/tri");
await sendNotification({ title: "Tri", body: "Native notification" });
```

## GeckoView on Android

GeckoView is opt-in. `tri-android` declares it as `compileOnly`, so applications that only use the
default AndroidX WebView do not download or package GeckoView.

To use it, add the Mozilla repository and the universal GeckoView artifact to the Android application,
then use `GeckoViewTriWebView` from `createWebView`:

```kotlin
repositories {
    maven("https://maven.mozilla.org/maven2")
}

dependencies {
    implementation("org.mozilla.geckoview:geckoview:162.0.20261204170453")
}

override fun createWebView(runtime: TriRuntime): TriAndroidWebViewStrategy =
    GeckoViewTriWebView(this, runtime.config)
```

The universal `geckoview` artifact contains every supported ABI. GeckoView 162 requires
`minSdk 26` and `compileSdk 37.2`. The selected strategy loads the frontend as a built-in
WebExtension and expects the application's frontend at `assets/tri-gecko/`; the example Android
applications copy their generated frontend there and show a startup dialog to choose System
WebView or GeckoView. See [Android runtime](document/guide/android.md) for the asset
layout, bridge behavior, and limitations.

## Platforms

| Platform | Runtime |
| --- | --- |
| Desktop | JVM, macOS arm64/x64 (Kotlin/Native), Linux (Kotlin/Native) |
| Android | AndroidX WebKit (default), optional GeckoView |
| iOS | WKWebView |

## Versions

The framework version is `0.1.0`. Plugin versions are independent.

| Plugin | Maven artifact | npm package | Version |
| --- | --- | --- | --- |
| fs | `tri-plugin-fs` | `tri-plugin-fs` | `0.1.0` |
| clipboard | `tri-plugin-clipboard` | `tri-plugin-clipboard` | `0.1.0` |
| deep-linking | `tri-plugin-deep-linking` | `tri-plugin-deep-linking` | `0.1.0` |
| opener | `tri-plugin-opener` | `tri-plugin-opener` | `0.1.0` |
| notification | `tri-plugin-notification` | `tri-plugin-notification` | `0.1.0` |

## Documentation

The bilingual VitePress site lives in [`document/`](document/). English is the default locale and
Chinese is available under `/zh/`.

```bash
cd document
bun install
bun run dev
```

Build the static site with `bun run build`.

## License

[MIT](LICENSE)
