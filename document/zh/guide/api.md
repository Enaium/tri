---
title: API 与 TypeScript
description: 声明类型安全 RPC 接口并使用生成的客户端。
---

# API 与 TypeScript

## 声明接口

```kotlin
@TriApi(name = "user")
public interface UserApi {
    public suspend fun find(id: String): User?
    public suspend fun list(limit: Int = 20): List<User>
}
```

`@TriApi` 的 `name` 决定生成客户端的属性名，`rpcPrefix` 可以覆盖完整 RPC 命名空间。插件使用
`rpcPrefix = "plugin.<id>"`。

## 支持的类型

`@Serializable` 数据类、嵌套类、泛型、枚举、密封类、List、Map 和类型别名都会映射到
TypeScript。Kotlin 可空类型变为 `T | null`，带默认值的 Kotlin 属性变为 TypeScript 可选属性。

```kotlin
@Serializable
public data class Page<T>(
    public val items: List<T>,
    public val next: String? = null,
)
```

```ts
export interface Page<T> {
    items: T[];
    next?: string | null;
}
```

## 生成的客户端

生成的 `tri` 对象按 `@TriApi(name)` 组织客户端：

```ts
import { tri } from "./tri/generated";

const user = await tri.user.find("42");
await tri.user.list();
```

## RPC 与事件

RPC 方法是请求/响应模式；事件是双向 payload。可以使用生成的事件类型，或运行时的 `emit`、
`on`、`once` 辅助方法。

API 声明应放在未应用 embed-resource 插件的模块中，避免 KSP、TypeScript 生成和资源嵌入之间
产生任务循环。

## 桌面应用菜单

`TriDesktopConfig.menu` 会在 macOS、Windows 和 Linux 上安装原生菜单栏。macOS 上第一个根子菜单
就是应用菜单，应放在 `File`、`Edit` 等菜单之前；Windows 和 Linux 会直接显示所有根子菜单。
点击普通项或复选项会通过 `TriDesktopApplication.MENU_EVENT` 发送 JSON 数据，例如
`{"id":"open"}`。

```kotlin
val application = TriDesktopApplication(
    runtime = runtime,
    config = TriDesktopConfig(
        menu = TriMenu(
            listOf(
                TriMenuItem.Submenu("我的应用", listOf(TriMenuItem.Action("quit", "Quit"))),
                TriMenuItem.Submenu("File", listOf(TriMenuItem.Action("open", "Open"))),
            ),
        ),
    ),
)
```

JVM 目标基于 JDK 25 并使用 FFM，启动时需要添加
`--enable-native-access=ALL-UNNAMED`（示例已经自动配置）。


## 内置 TypeScript API

桌面内置 API 通过 `@enaium/tri-api` npm 包提供，使用子路径导入，而不是生成的应用客户端：

```bash
npm install @enaium/tri-api
```

```ts
import { Menu } from "@enaium/tri-api/menu";

await using menu = await Menu.new({
  items: [
    { id: "quit", text: "Quit", action: () => console.log("quit") },
    { id: "status", text: "Status: Processing..." },
    { item: "Separator" },
    { id: "disabled", text: "Disabled", enabled: false },
  ],
});

await menu.setAsAppMenu();
const status = await menu.get("status");
await status?.setText("Status: Ready");
```

菜单 API 仅支持桌面端。因为 Windows、GTK 和 AppKit 的菜单栏都由根子菜单组成，根级命令项会被
自动归入 `Application` 子菜单。需要 `File` 等具名顶级菜单时，请使用 `Submenu` 或带 `items`
的配置对象。


### 窗口标题

桌面原生窗口标题可以在运行时修改：

```ts
import { setTitle } from "@enaium/tri-api/window";

await setTitle("My Project - Tri");
```

Kotlin 侧可以调用 `TriDesktopApplication.setTitle`。在 `run()` 之前调用会在窗口创建时应用。
该 API 仅支持桌面端。


### 事件

应用、插件和 Tri 内置事件都可以使用内置事件辅助函数：

```ts
import { listen, TriEvent } from "@enaium/tri-api/event";

const unlisten = await listen(TriEvent.MENU_CLICKED, (event) => {
  console.log("menu item", event.payload);
});

unlisten();
```

内置常量覆盖 `tri:insets`、`tri:menu`，以及桌面窗口事件：
`WINDOW_CREATED`、`WINDOW_DESTROYED`、`WINDOW_RESIZED`、`WINDOW_FOCUS`、`WINDOW_BLUR`、
`WINDOW_MINIMIZED`、`WINDOW_MAXIMIZED`、`WINDOW_DECORATED`。`listen` 接受任意事件名，返回一个
Promise，解析为可重复调用的取消监听函数。另有 `once` 和 `emit`。

## 系统 Insets

Android 15 对 targetSdk 35 及以上的应用强制启用 edge-to-edge。`TriAndroidActivity` 会启用
edge-to-edge，并让 WebView 保持全窗口，然后把系统栏和刘海尺寸暴露给 JavaScript。不要假设
WebView 已经被自动缩小到系统栏以内。

```ts
const insets = await tri.system.getInsets();
const root = document.documentElement;
root.style.setProperty("--tri-inset-top", `${insets.top}px`);
root.style.setProperty("--tri-inset-bottom", `${insets.bottom}px`);

const unsubscribe = tri.system.onInsetsChange((next) => {
  root.style.setProperty("--tri-inset-top", `${next.top}px`);
  root.style.setProperty("--tri-inset-bottom", `${next.bottom}px`);
});
```

数值单位是 CSS 像素，已经换算过设备密度。同样的数据也会以 `tri:insets` 事件发送。目前 Android
会提供这些值，其他目标返回零；其他平台仍可使用各自的原生安全区能力。

请使用这些值为页面、头部和底部固定控件增加留白。Tri 不会自动给 WebView 增加 padding，以保留
全屏布局和 edge-to-edge 背景。较新的 Android WebView 也支持
`env(safe-area-inset-*)`；需要兼容旧版 WebView 时使用 `tri.system.getInsets()`。
