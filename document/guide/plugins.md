---
title: Plugins
description: Extend Tri with typed Kotlin APIs, Maven artifacts, and npm clients.
---

# Plugins

Plugins package optional native functionality into a Kotlin API, a Maven artifact, and a matching
npm client.

## Kotlin API

```kotlin
@TriApi(name = "clipboard", rpcPrefix = "plugin.clipboard")
public interface ClipboardApi {
    public suspend fun readText(): String?
    public suspend fun writeText(text: String)
    public suspend fun hasText(): Boolean
}
```

The implementation installs the generated adapter during `TriPlugin.install`:

```kotlin
runtime.plugins.install(ClipboardPlugin())
```

`TriPluginContext` namespaces plain `rpc` handlers and tears down plugin registrations when its
handle is closed.

## Packaging

Plugin projects apply the same Tri Gradle plugin for npm packaging:

```kotlin
plugins {
    id("cn.enaium.tri") version "<version>"
}
```

It generates the TypeScript client from the KSP schema, builds the npm package, and exposes
`npmPackage` for a tarball. Maven publication is configured independently with Vanniktech.

## Official plugins

- [File System](/guide/fs) ❌ FileKit-backed paths, metadata, binary/text IO, and pickers
- [Clipboard](/guide/clipboard) ❌ plain-text system clipboard access
- [Deep Linking](/guide/deep-linking) ❌ incoming link parsing, cold-start replay, and events
- [Opener](/guide/opener) ❌ browser, in-app browser, email, maps, phone, SMS, and app hints
- [Notification](/guide/notification) ❌ native local notifications with permission handling

Each official plugin has two independent artifacts: a Kotlin runtime artifact on Maven Central and a
TypeScript client on npm. Plugin versions are independent from the framework version; use
the coordinates in the table. Add the Maven coordinate to the Kotlin source set that uses the plugin,
and install the matching npm package in the frontend. The Maven Central and npm badges on each plugin
page resolve the latest published versions automatically.

| Plugin | Maven artifact | npm package |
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

## Platform support

Maven artifacts are published for the Kotlin targets below; npm clients are platform-independent.

| Platform | Architecture | fs | clipboard | deep-linking | opener | notification |
| --- | --- | --- | --- | --- | --- | --- |
| JVM desktop (Windows/macOS/Linux) | JVM 25 | ✅ | ✅ | ✅ | ✅ | ✅ |
| Android | ABI selected by the app | ✅ | ✅ | ✅ | ✅ | ✅ |
| iOS device | arm64 | ✅ | ✅ | ✅ | ✅ | ✅ |
| iOS simulator | arm64 | ✅ | ✅ | ✅ | ✅ | ✅ |
| macOS | arm64 | ✅ | ✅ | ✅ | ✅ | ✅ |
| macOS | x64 | ❌ | ✅ | ✅ | ✅ | ✅ |
| Linux | x64 | ✅ | ✅ | ✅ | ✅ | ✅ |
| Linux | arm64 | ✅ | ✅ | ✅ | ✅ | ✅ |
| Windows native | x64 (MinGW) | ✅ | ✅ | ✅ | ✅ | ✅ |

- Android artifacts require minSdk 24.
- iOS supports arm64 devices and arm64 simulators; no x64 simulator target is published.
- `fs` does not publish macOS x64 because FileKit 0.17.1 has no macOS x64 artifact.
