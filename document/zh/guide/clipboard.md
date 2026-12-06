---
title: 剪贴板插件
description: 读写系统剪贴板。
---

# 剪贴板插件

`clipboard` 插件暴露纯文本系统剪贴板访问。

## 安装

```kotlin
runtime.plugins.install(ClipboardPlugin())
```

系统剪贴板通过 `TriRuntime.platformContext` 延迟创建。因此 Android Activity 可以在插件安装
之后、第一次调用之前附加。

## API

```ts
import { hasText, readText, writeText } from "tri-plugin-clipboard";

await writeText("Tri 很好用");
console.log(await readText());
console.log(await hasText());
```

| 方法 | 结果 |
| --- | --- |
| `readText()` | 当前文本，或 `null` |
| `writeText(text)` | 写入文本 |
| `hasText()` | 是否存在文本 |

插件使用 Klip，支持本仓库中的 JVM、Android、macOS、Linux、MinGW 以及 iOS 模拟器/设备目标。
Linux 剪贴板在 Wayland 下需要 `wl-paste`/`wl-copy`，在 X11 下需要 `xclip`。
