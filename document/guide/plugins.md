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
    alias(libs.plugins.tri.plugin)
}
```

It generates the TypeScript client from the KSP schema, builds the npm package, and exposes
`npmPackage` for a tarball. Maven publication is configured independently with Vanniktech.

## Bundled plugins

- [File System](/guide/fs) — FileKit-backed paths, metadata, binary/text IO, and pickers
- [Clipboard](/guide/clipboard) — plain-text system clipboard access
- [Deep Linking](/guide/deep-linking) — incoming link parsing, cold-start replay, and events
- [Opener](/guide/opener) — browser, in-app browser, email, maps, phone, SMS, and app hints
- [Notification](/guide/notification) — native local notifications with permission handling

npm packages:

```bash
npm install tri-plugin-fs
npm install tri-plugin-clipboard
npm install tri-plugin-deep-linking
npm install tri-plugin-opener
npm install tri-plugin-notification
```
