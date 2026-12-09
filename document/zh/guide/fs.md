---
title: 文件系统插件
description: FileKit 风格的文件操作、根目录和原生选择器。
---

# 文件系统插件

`fs` 插件通过 FileKit 风格的 API 暴露应用私有根目录和用户选择的位置。

## 依赖

[![Maven Central](https://img.shields.io/maven-central/v/cn.enaium.tri/tri-plugin-fs?label=Maven%20Central)](https://central.sonatype.com/artifact/cn.enaium.tri/tri-plugin-fs)
[![npm](https://img.shields.io/npm/v/@enaium/tri-plugin-fs?label=npm)](https://www.npmjs.com/package/@enaium/tri-plugin-fs)

Kotlin 运行时 Maven 坐标（将 `<version>` 替换为徽标中的最新版本）：

```kotlin
commonMain.dependencies {
    implementation("cn.enaium.tri:tri-plugin-fs:<version>")
}
```

npm 客户端：

```bash
npm install @enaium/tri-plugin-fs
```

## 支持的平台

| 平台 | 架构 | 支持 |
| --- | --- | --- |
| JVM 桌面（Windows/macOS/Linux） | JVM 25 | ✅ |
| Android | ABI 由应用决定 | ✅ |
| iOS 真机 | arm64 | ✅ |
| iOS 模拟器 | arm64 | ✅ |
| macOS | arm64 | ✅ |
| macOS | x64 | ❌ |
| Linux | x64 | ✅ |
| Linux | arm64 | ✅ |
| Windows 原生 | x64 | ✅ |

Android 要求 minSdk 24。iOS 仅支持 arm64 真机和 arm64 模拟器。

`fs` 不支持 macOS x64，因为 FileKit 0.17.1 没有该平台的构件。

## 运行时安装

```kotlin
runtime.plugins.install(FileSystemPlugin())
```

内置根目录为 `files` 和 `cache`。应用私有路径使用相对 POSIX 路径；绝对路径和 `..` 穿越
会被拒绝。

## 选择器

```kotlin
@Serializable
public enum class FsFileType { FILE, IMAGE, VIDEO, IMAGE_AND_VIDEO }

@Serializable
public enum class FsFilePickerMode { SINGLE, MULTIPLE }
```

`openFilePicker`、`openDirectoryPicker` 和 `openFileSaver` 对应 FileKit。选择的文件以相对
根目录的 `FsPickedFile` 返回。文件所在父目录会注册为 `picked-*` 根目录；使用完毕后调用
`releaseRoot`。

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

## 文件操作

文件操作与 FileKit 命名保持一致：

| 操作 | 方法 |
| --- | --- |
| 文本 | `readString`、`writeString` |
| 二进制 | `readBytes`、`writeBytes` |
| 元数据 | `info`、`exists`、`size`、`name`、`mimeType`、`lastModified`、`createdAt` |
| 目录 | `list`、`walk`、`createDirectories` |
| 变更 | `copyTo`、`copyRecursively`、`atomicMove`、`truncate` |
| 删除 | `delete` |

TypeScript 中的二进制方法使用 `number[]`，对应 Kotlin 的 `ByteArray`。

## 平台说明

选择器使用 FileKit Dialogs。标题和初始目录的支持程度取决于平台；Android 会忽略对话框标题。
Android 上由 `TriAndroidActivity` 提供对话框所需的 Activity。FileKit 0.17.1 没有发布 macOS x64
产物，因此 fs 插件支持 `macosArm64`，不支持 `macosX64`。
