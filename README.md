# Tri

Tri is a Kotlin Multiplatform WebView application framework. Write business logic and native capabilities in Kotlin, build the interface with any web frontend, and connect both through type-safe RPC and events.

## Features

- Shared Kotlin code across desktop, Android, and iOS
- Desktop support for both JVM and Kotlin/Native
- AndroidX WebKit on Android and WKWebView on iOS
- Frontend agnostic: Tri serves built static assets from any web stack, including plain HTML/JavaScript
- Kotlin API declarations generate TypeScript clients and type definitions
- Embedded binary resources, type-safe RPC, and bidirectional events
- Native platform code remains customizable: activities, view controllers, windows, and system UI behavior stay under application control

## Examples

| Example | Frontend | Description |
| --- | --- | --- |
| [`examples/basic`](examples/basic) | Vue 3 | Kotlin and Vue types, RPC, and events |
| [`examples/todo`](examples/todo) | React 19 | Todo CRUD example |

## Platforms

| Platform | Runtime |
| --- | --- |
| Desktop | JVM, macOS (Kotlin/Native), Linux (Kotlin/Native) |
| Android | AndroidX WebKit |
| iOS | WKWebView |

## Version

Current version: `0.1.0`

## License

[MIT](LICENSE)
