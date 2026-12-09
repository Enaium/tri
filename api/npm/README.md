# @enaium/tri-api

TypeScript clients for Tri's built-in desktop APIs.

## Installation

[npm package](https://www.npmjs.com/package/@enaium/tri-api):

```bash
npm install @enaium/tri-api
```


## Menu

```ts
import { Menu } from "@enaium/tri-api/menu";

await using menu = await Menu.new({
  items: [
    {
      id: "quit",
      text: "Quit",
      action: () => console.log("quit pressed"),
    },
    {
      id: "check_item",
      text: "Check Item",
      checked: true,
    },
    { item: "Separator" },
    {
      id: "disabled_item",
      text: "Disabled Item",
      enabled: false,
    },
    {
      id: "status",
      text: "Status: Processing...",
    },
  ],
});

await menu.setAsAppMenu();

const status = await menu.get("status");
await status?.setText("Status: Ready");
```

The menu API is available on desktop targets. Top-level command items are grouped into an
`Application` submenu because Windows and GTK menu bars require root submenus; macOS follows the
same AppKit rule. Use `Submenu`/submenu options to build named top-level menus such as `File`.

The Kotlin side must be a `TriDesktopApplication`; it registers the built-in `menu.set` and
`menu.clear` RPC methods and emits `tri:menu` when a native item is clicked.

## Window title

```ts
import { setTitle } from "@enaium/tri-api/window";

await setTitle("My Project - Tri");
```

`setTitle` changes the native desktop window title at runtime. The Kotlin side must be a
`TriDesktopApplication`; it registers the built-in `window.setTitle` RPC method. The same operation
is available as `TriDesktopApplication.setTitle` from Kotlin. This API is desktop-only.

## Build

```bash
cd api/npm
npm install
npm run build
```

## Events

```ts
import { listen, TriEvent } from "@enaium/tri-api/event";

const unlisten = await listen(TriEvent.MENU_CLICKED, (event) => {
  console.log("menu item", event.payload);
});

const unsubscribeInsets = await listen(TriEvent.INSETS_CHANGED, (event) => {
  console.log("insets", event.payload);
});

const unsubscribeResize = await listen(TriEvent.WINDOW_RESIZED, (event) => {
  console.log("window size", event.payload);
});

const unsubscribeDestroyed = await listen(TriEvent.WINDOW_DESTROYED, () => {
  console.log("window destroyed");
});

unlisten();
unsubscribeInsets();
unsubscribeResize();
unsubscribeDestroyed();
```

Built-in constants cover `tri:insets`, `tri:menu`, and desktop window events (`created`, `destroyed`, `resized`, `focus`, `blur`, `minimized`, `maximized`, `decorated`).
`listen` also accepts any application or plugin event name. It returns a Promise resolving to an
unlisten function. `once` and `emit` are also exported.
