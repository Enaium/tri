# Tri

<p align="center">
  <img src="logo.svg" alt="Tri logo" width="144" height="144">
</p>

Tri is a Kotlin Multiplatform WebView application framework. Write business logic and native capabilities in Kotlin, build the interface with any web frontend, and connect both through type-safe RPC and events.

## Features

- Shared Kotlin code across desktop, Android, and iOS
- Desktop support for both JVM and Kotlin/Native
- AndroidX WebKit on Android and WKWebView on iOS
- Frontend agnostic: Tri serves built static assets from any web stack, including plain HTML/JavaScript
- Kotlin API declarations generate TypeScript clients and type definitions
- Embedded binary resources, type-safe RPC, and bidirectional events
- Native platform code remains customizable: activities, view controllers, windows, and system UI behavior stay under application control
- Extensible runtime plugins with namespaced RPC/events; bundled fs and clipboard plugins cover FileKit-style storage and file/directory dialogs plus native clipboard access, with typed npm clients

## Examples

| Example | Frontend | Description |
| --- | --- | --- |
| [`examples/basic`](examples/basic) | Vue 3 | Kotlin and Vue types, RPC, and events |
| [`examples/todo`](examples/todo) | React 19 | Todo CRUD example |

## Plugins

Plugins extend the runtime with typed npm clients and Maven artifacts. Declare an API interface
with `@TriApi`, implement it in Kotlin, and KSP generates both the native adapter and TypeScript
surface. Applying `alias(libs.plugins.tri.plugin)` adds the npm schema, generation, build, and pack
tasks from the Tri Gradle plugin.

```ts
import { readText, writeText } from "tri-plugin-clipboard";
import { openDirectoryPicker, walk } from "tri-plugin-fs";

await writeText("hello");
const root = await openDirectoryPicker();
if (root) console.log(await walk("", null, root.id));
```

## Platforms

| Platform | Runtime |
| --- | --- |
| Desktop | JVM, macOS arm64/x64 (Kotlin/Native), Linux (Kotlin/Native) |
| Android | AndroidX WebKit |
| iOS | WKWebView |

## Versions

The framework version is `0.1.0`. Plugin versions are independent.

| Plugin | Maven artifact | npm package | Version |
| --- | --- | --- | --- |
| fs | `tri-plugin-fs` | `tri-plugin-fs` | `0.1.0` |
| clipboard | `tri-plugin-clipboard` | `tri-plugin-clipboard` | `0.1.0` |

## Documentation

The bilingual VitePress site lives in [`document/`](document/). English is the default locale and
Chinese is available under `/zh/`.

```bash
cd document
bun install
bun run dev
```

Build the static site with `bun run build`.

## License

[MIT](LICENSE)
