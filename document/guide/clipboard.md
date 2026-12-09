---
title: Clipboard Plugin
description: Read and write the system clipboard.
---

# Clipboard Plugin

The `clipboard` plugin exposes plain-text access to the system clipboard.

## Dependencies

[![Maven Central](https://img.shields.io/maven-central/v/cn.enaium.tri/tri-plugin-clipboard?label=Maven%20Central)](https://central.sonatype.com/artifact/cn.enaium.tri/tri-plugin-clipboard)
[![npm](https://img.shields.io/npm/v/@enaium/tri-plugin-clipboard?label=npm)](https://www.npmjs.com/package/@enaium/tri-plugin-clipboard)

Kotlin runtime artifact (replace `<version>` with the badge version):

```kotlin
commonMain.dependencies {
    implementation("cn.enaium.tri:tri-plugin-clipboard:<version>")
}
```

npm client:

```bash
npm install @enaium/tri-plugin-clipboard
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
runtime.plugins.install(ClipboardPlugin())
```

The plugin uses `ClipboardManager` from `io.github.mobilebytelabs:cmp-clipboard`. That library
resolves its platform implementation itself, including Android's ContentProvider auto-init, so no
Activity or platform context has to be attached.

## API

```ts
import { hasText, readText, writeText } from "@enaium/tri-plugin-clipboard";

await writeText("Tri is awesome");
console.log(await readText());
console.log(await hasText());
```

| Method | Result |
| --- | --- |
| `readText()` | current text, or `null` |
| `writeText(text)` | writes the text |
| `hasText()` | whether text is available |
