---
title: Clipboard Plugin
description: Read and write the system clipboard.
---

# Clipboard Plugin

The `clipboard` plugin exposes plain-text access to the system clipboard.

## Install

```kotlin
runtime.plugins.install(ClipboardPlugin())
```

The system clipboard is created lazily from `TriRuntime.platformContext`, so an Android activity
may be attached after plugin installation but before the first call.

## API

```ts
import { hasText, readText, writeText } from "tri-plugin-clipboard";

await writeText("Tri is awesome");
console.log(await readText());
console.log(await hasText());
```

| Method | Result |
| --- | --- |
| `readText()` | current text, or `null` |
| `writeText(text)` | writes the text |
| `hasText()` | whether text is available |

The plugin uses Klip and targets JVM, Android, macOS, Linux, MinGW, and iOS simulator/device
targets supported by this repository. Linux clipboard access requires `wl-paste`/`wl-copy` on
Wayland or `xclip` on X11.
