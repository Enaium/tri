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

Plugin projects apply the packaging plugin:

```kotlin
plugins {
    id("cn.enaium.tri.plugin") version "0.1.0"
}
```

It generates the TypeScript client from the KSP schema, builds the npm package, and exposes
`npmPackage` for a tarball. Maven publication is configured independently with Vanniktech.

## Official plugins

- [File System](/guide/fs) — FileKit-backed paths, metadata, binary/text IO, and pickers
- [Clipboard](/guide/clipboard) — plain-text system clipboard access
- [Deep Linking](/guide/deep-linking) — incoming link parsing, cold-start replay, and events
- [Opener](/guide/opener) — browser, in-app browser, email, maps, phone, SMS, and app hints
- [Notification](/guide/notification) — native local notifications with permission handling

Each official plugin has two independent artifacts: a Kotlin runtime artifact on Maven Central and a
TypeScript client on npm. Plugin versions are independent from the framework version; the current
official plugin version is 0.1.0. Add the Maven coordinate to the Kotlin source set that uses the plugin,
and install the matching npm package in the frontend.

| Plugin | Maven artifact | npm package |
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
