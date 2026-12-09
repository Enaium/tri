# Tri

![Tri logo](logo.svg)

Tri is a Kotlin Multiplatform WebView application framework. Applications keep their business
logic and native capabilities in shared Kotlin, build the interface with any web frontend, and
connect both through a typed RPC and event bridge.

## What Tri provides

- Shared Kotlin application code across desktop, Android, and iOS.
- Desktop support for both JVM and Kotlin/Native.
- AndroidX WebKit by default on Android, an optional GeckoView strategy, and WKWebView on iOS.
- A frontend-agnostic resource pipeline for Vue, React, Svelte, plain HTML/JavaScript, and other
  web toolchains.
- Kotlin API declarations that generate TypeScript clients and type definitions.
- Embedded resources, typed RPC, bidirectional events, and runtime plugins.
- Native platform code remains available for windows, activities, view controllers, menus,
  dialogs, back handling, insets, and other platform-specific behavior.
- Native desktop menus on macOS, Windows, and Linux, backed by AppKit, Win32, and GTK4.
- Built-in desktop and mobile APIs for menus, events, window titles, insets, alerts, and history.
- Extensible plugins for files, clipboard, deep links, URL opening, and native notifications.
- Desktop installers for JVM distributions, macOS DMG/PKG, Windows MSI, and Linux
  DEB/RPM/Flatpak/AppImage.

The current framework version is 0.1.0. The Gradle plugin and official plugins are versioned
independently.

## Platforms

| Platform | Runtime |
| --- | --- |
| Desktop | JVM, macOS arm64/x64, Linux |
| Android | AndroidX WebKit by default; GeckoView opt-in |
| iOS | WKWebView |

## Ecosystem

Tri is developed as a shared runtime with a Gradle build plugin and typed JavaScript packages.
The Gradle plugin coordinates frontend builds, resource embedding, TypeScript generation, npm
packaging for plugins, and desktop installer generation.

Built-in JavaScript APIs and official plugin clients are published under the @enaium npm scope.
The @enaium/tri-api package contains the built-in menu, window, and event APIs. Official plugin
clients cover @enaium/tri-plugin-fs, @enaium/tri-plugin-clipboard,
@enaium/tri-plugin-deep-linking, @enaium/tri-plugin-opener, and
@enaium/tri-plugin-notification.

Maven artifacts remain under the cn.enaium.tri group, including tri-core, tri-desktop, tri-android,
tri-ios, tri-gradle-plugin, and the tri-plugin-* plugin artifacts.

Tri applications can opt into GeckoView on Android by adding the Mozilla GeckoView dependency and
selecting the GeckoView webview strategy. The Android examples include a startup chooser for
System WebView and GeckoView.

## Examples

| Example | Frontend | Description |
| --- | --- | --- |
| [examples/basic](examples/basic) | Vue 3 | Kotlin/Vue types, RPC, and events |
| [examples/todo](examples/todo) | React 19 | Todo CRUD application |
| [examples/tiny](examples/tiny) | Vite HTML | Minimal JVM/native desktop, Android, and iOS application |

## Documentation

The bilingual documentation site is available in the [document](document/) directory. English is the default
locale and Chinese is available under the /zh path.

## License

Tri is released under the MIT License.
