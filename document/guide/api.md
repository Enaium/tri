---
title: API & TypeScript
description: Declare typed RPC interfaces and consume generated clients.
---

# API & TypeScript

## Declare the interface

```kotlin
@TriApi(name = "user")
public interface UserApi {
    public suspend fun find(id: String): User?
    public suspend fun list(limit: Int = 20): List<User>
}
```

`@TriApi` supports a `name` for the generated client and an optional `rpcPrefix` for full RPC
method namespaces. Plugins use `rpcPrefix = "plugin.<id>"`.

## Supported models

`@Serializable` data classes, nested classes, generics, enums, sealed classes, lists, maps, and
type aliases are mapped to TypeScript. Nullable Kotlin types become `T | null`. Properties with
Kotlin defaults become optional TypeScript properties.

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

## Generated client

The generated `tri` object groups clients by `@TriApi(name)`:

```ts
import { tri } from "./tri/generated";

const user = await tri.user.find("42");
await tri.user.list();
```

## RPC and events

RPC methods are request/response. Events are server-to-client or client-to-server payloads; use
the generated event types or the runtime's `emit`, `on`, and `once` helpers.

Keep API declarations in a module that does not apply the embed-resource plugin. This avoids a
task cycle between KSP, TypeScript generation, and resource embedding.

## Desktop application menu

`TriDesktopConfig.menu` installs a native menu bar on macOS, Windows, and Linux. On macOS the first
root submenu is the application menu, so add it before `File`, `Edit`, and other submenus; Windows
and Linux show the root submenus directly. Clicking an action or check item emits
`TriDesktopApplication.MENU_EVENT` with a JSON payload such as `{"id":"open"}`.

```kotlin
val application = TriDesktopApplication(
    runtime = runtime,
    config = TriDesktopConfig(
        menu = TriMenu(
            listOf(
                TriMenuItem.Submenu("My App", listOf(TriMenuItem.Action("quit", "Quit"))),
                TriMenuItem.Submenu("File", listOf(TriMenuItem.Action("open", "Open"))),
            ),
        ),
    ),
)
```

The JVM target runs on JDK 25 and uses FFM, so run it with
`--enable-native-access=ALL-UNNAMED` (the examples configure this automatically).


## Built-in TypeScript APIs

Core desktop APIs ship as the `@enaium/tri-api` npm package. Import subpaths instead of generated
application clients:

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

The menu API is desktop-only. Root command items are grouped into an `Application` submenu
because Windows, GTK, and AppKit menu bars are built from root submenus. Use `Submenu` or an
options object with `items` for named top-level menus such as `File`.


### Window title

The native desktop window title can be changed at runtime:

```ts
import { setTitle } from "@enaium/tri-api/window";

await setTitle("My Project - Tri");
```

Kotlin callers can use `TriDesktopApplication.setTitle`. Calls made before `run()` are applied
when the window is created. This API is desktop-only.


### Events

Use the built-in event helper for application, plugin, and Tri events:

```ts
import { listen, TriEvent } from "@enaium/tri-api/event";

const unlisten = await listen(TriEvent.MENU_CLICKED, (event) => {
  console.log("menu item", event.payload);
});

unlisten();
```

Built-in constants cover `tri:insets`, `tri:menu`, and desktop window events: `WINDOW_CREATED`, `WINDOW_DESTROYED`, `WINDOW_RESIZED`, `WINDOW_FOCUS`, `WINDOW_BLUR`,
`WINDOW_MINIMIZED`, `WINDOW_MAXIMIZED`, and `WINDOW_DECORATED`. `listen` accepts any event name and
returns a Promise resolving to an idempotent unlisten function. `once` and `emit` are also
available.

## System insets

Android 15 enforces edge-to-edge for apps targeting SDK 35 or newer. `TriAndroidActivity` enables
edge-to-edge and keeps the WebView full-window, then publishes the current system-bar and display
cutout sizes to JavaScript. Do not assume the WebView itself has been inset.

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

Values are CSS pixels and already account for the device density. The same payload is emitted as
the `tri:insets` event. Android supplies the values; other targets currently report zero, where
their native safe-area behavior remains available through the platform view.

Use the values for page padding, headers, and fixed bottom controls. Tri deliberately does not
automatically pad the WebView, so fullscreen layouts and edge-to-edge backgrounds remain possible.
Modern Android WebViews may also support `env(safe-area-inset-*)`; use `tri.system.getInsets()`
when compatibility with older WebViews is required.
