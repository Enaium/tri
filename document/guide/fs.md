---
title: File System Plugin
description: FileKit-style file operations, roots, and native pickers.
---

# File System Plugin

The `fs` plugin exposes app-private roots and user-selected locations through a FileKit-style
API.

## Dependencies

[![Maven Central](https://img.shields.io/maven-central/v/cn.enaium.tri/tri-plugin-fs?label=Maven%20Central)](https://central.sonatype.com/artifact/cn.enaium.tri/tri-plugin-fs)
[![npm](https://img.shields.io/npm/v/@enaium/tri-plugin-fs?label=npm)](https://www.npmjs.com/package/@enaium/tri-plugin-fs)

Kotlin runtime artifact (replace `<version>` with the badge version):

```kotlin
commonMain.dependencies {
    implementation("cn.enaium.tri:tri-plugin-fs:<version>")
}
```

npm client:

```bash
npm install @enaium/tri-plugin-fs
```

## Supported platforms

| Platform | Architecture | Supported |
| --- | --- | --- |
| JVM desktop (Windows/macOS/Linux) | JVM 25 | ✅ |
| Android | ABI selected by the app | ✅ |
| iOS device | arm64 | ✅ |
| iOS simulator | arm64 | ✅ |
| macOS | arm64 | ✅ |
| macOS | x64 | ❌ |
| Linux | x64 | ✅ |
| Linux | arm64 | ✅ |
| Windows native | x64 | ✅ |

Android requires minSdk 24. iOS supports arm64 devices and arm64 simulators only.

`fs` does not support macOS x64 because FileKit 0.17.1 has no macOS x64 artifact.

## Install in the runtime

```kotlin
runtime.plugins.install(FileSystemPlugin())
```

The built-in roots are `files` and `cache`. App-private paths are relative POSIX paths; absolute
paths and `..` traversal are rejected.

## Pickers

```kotlin
@Serializable
public enum class FsFileType { FILE, IMAGE, VIDEO, IMAGE_AND_VIDEO }

@Serializable
public enum class FsFilePickerMode { SINGLE, MULTIPLE }
```

`openFilePicker`, `openDirectoryPicker`, and `openFileSaver` mirror FileKit. Picked files are
returned as root-relative `FsPickedFile` values. Selected parent directories are registered as
`picked-*` roots; call `releaseRoot` when finished.

```ts
import {
  openDirectoryPicker,
  openFilePicker,
  openFileSaver,
  readString,
  releaseRoot,
  writeString,
} from "@enaium/tri-plugin-fs";

const [file] = await openFilePicker("FILE", ["txt"], "SINGLE");
if (file) {
  const text = await readString(file.path, file.root);
  await writeString(file.path, text + "\n", true, true, file.root);
  await releaseRoot(file.root);
}

const root = await openDirectoryPicker();
if (root) await releaseRoot(root.id);

const saved = await openFileSaver("notes.txt", "txt");
```

## File operations

File operations follow FileKit names:

| Operation | Method |
| --- | --- |
| Text | `readString`, `writeString` |
| Binary | `readBytes`, `writeBytes` |
| Metadata | `info`, `exists`, `size`, `name`, `mimeType`, `lastModified`, `createdAt` |
| Directories | `list`, `walk`, `createDirectories` |
| Changes | `copyTo`, `copyRecursively`, `atomicMove`, `truncate` |
| Removal | `delete` |

Binary methods return and accept `number[]` in TypeScript, matching Kotlin `ByteArray`.

## Platform notes

Pickers use FileKit Dialogs. Dialog titles and initial directories are platform-dependent; Android
ignores dialog titles. On Android, `TriAndroidActivity` supplies the activity required by the
dialog host. FileKit 0.17.1 does not publish a macOS x64 artifact, so the fs plugin supports
`macosArm64` rather than `macosX64`.
