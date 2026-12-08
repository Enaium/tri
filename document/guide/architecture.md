---
title: Architecture
description: How Tri connects Kotlin, resources, WebViews, and frontend code.
---

# Architecture

Tri has three layers: a Kotlin runtime, a platform WebView adapter, and a generated frontend
client.

## Modules

| Module | Responsibility |
| --- | --- |
| `tri-annotations` | `@TriApi` marker |
| `tri-core` | Resource manager, RPC router, events, bridge protocol, plugin manager |
| `tri-desktop` | Saucer-backed JVM and Kotlin/Native desktop adapter |
| `tri-android` | Pluggable Android WebView strategies (system default, optional GeckoView) and activity helper |
| `tri-ios` | `WKURLSchemeHandler` and `WKScriptMessageHandler` adapter |
| `tri-codegen` | Schema merge and TypeScript generation |
| `tri-ksp` | Generates Kotlin adapters and schema JSON |
| `tri-gradle-plugin` | Frontend tasks, TypeScript generation, plugin npm packaging |
| `plugins/fs` | FileKit-backed file-system plugin |
| `plugins/clipboard` | cmp-clipboard-backed clipboard plugin |
| `plugins/deep-linking` | cmp-deep-link-backed deep-link plugin |
| `plugins/opener` | cmp-open-url-backed URL/opener plugin |
| `plugins/notification` | Native local notification plugin |

## Request flow

1. The frontend calls a generated client method.
2. The client sends a JSON RPC request through the bridge.
3. The platform adapter forwards the message to `TriRuntime`.
4. The RPC router invokes the registered Kotlin handler.
5. The result travels back as JSON and resolves the JavaScript promise.

Events use the same bridge in the opposite direction: Kotlin emits an event and JavaScript
listeners receive a payload.

## Resources

All platform adapters resolve requests through the same resource manager. The details differ:

- Desktop uses Saucer's custom scheme or embedded resources.
- Android uses `WebViewAssetLoader`.
- iOS uses a custom `WKURLSchemeHandler`.

SPA routes fall back to `index.html`, MIME types are resolved from extensions, and path traversal
is rejected.

## Native code remains native

Tri does not hide the platform shell. Applications can customize windows, activities, view
controllers, status bars, and dialogs directly in platform source sets.
