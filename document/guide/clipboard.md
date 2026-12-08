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

The plugin uses `ClipboardManager` from `io.github.mobilebytelabs:cmp-clipboard`. That library
resolves its platform implementation itself, including Android's ContentProvider auto-init, so no
Activity or platform context has to be attached.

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

The plugin targets JVM, Android, macOS arm64, Linux x64/arm64, MinGW x64, and
iOS device/simulator targets. Linux clipboard access requires `xclip` or `xsel`.
