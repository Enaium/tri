---
title: File System Plugin
description: FileKit-style file operations, roots, and native pickers.
---

# File System Plugin

The `fs` plugin exposes app-private roots and user-selected locations through a FileKit-style
API.

## Dependencies

Kotlin runtime artifact:

```kotlin
commonMain.dependencies {
    implementation("cn.enaium.tri:tri-plugin-fs:0.1.0")
}
```

npm client:

```bash
npm install @enaium/tri-plugin-fs
```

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
