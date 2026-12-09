---
title: 剪贴板插件
description: 读写系统剪贴板。
---

# 剪贴板插件

`clipboard` 插件暴露纯文本系统剪贴板访问。

## 依赖

Kotlin 运行时 Maven 坐标：

```kotlin
commonMain.dependencies {
    implementation("cn.enaium.tri:tri-plugin-clipboard:0.1.0")
}
```

npm 客户端：

```bash
npm install @enaium/tri-plugin-clipboard
```

## 运行时安装

```kotlin
runtime.plugins.install(ClipboardPlugin())
```

插件使用 `io.github.mobilebytelabs:cmp-clipboard` 的 `ClipboardManager`。该库会自行解析平台
实现，包括 Android 的 ContentProvider 自动初始化，因此不需要先附加 Activity 或平台上下文。

## API

```ts
import { hasText, readText, writeText } from "@enaium/tri-plugin-clipboard";

await writeText("Tri 很好用");
console.log(await readText());
console.log(await hasText());
```

| 方法 | 结果 |
| --- | --- |
| `readText()` | 当前文本，或 `null` |
| `writeText(text)` | 写入文本 |
| `hasText()` | 是否存在文本 |

插件支持 JVM、Android、macOS arm64、Linux x64/arm64、MinGW x64 以及 iOS 设备/模拟器目标。
Linux 剪贴板需要 `xclip` 或 `xsel`。
