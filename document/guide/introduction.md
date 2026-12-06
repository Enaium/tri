---
title: Introduction
description: What Tri is and how its Kotlin and web layers fit together.
---

# Introduction

Tri is a Kotlin Multiplatform framework for building web-tech applications with a native
WebView. Kotlin owns application logic and platform integration; the frontend owns presentation
and calls Kotlin through a typed RPC bridge.

## Runtime targets

| Platform | WebView integration |
| --- | --- |
| Desktop JVM | Saucer |
| macOS arm64/x64, Linux, MinGW native | Saucer |
| Android | AndroidX WebKit |
| iOS | WKWebView |

## What stays in Kotlin

- Application state, persistence, and system APIs
- Typed API declarations annotated with `@TriApi`
- Native window, activity, view-controller, and dialog configuration
- Static resource loading from embedded assets

## What stays in the frontend

Any web stack works: Vue, React, Svelte, Solid, or plain HTML and JavaScript. The frontend is
built into `src/commonMain/resources` and served by the platform adapter.

## Type-safe boundary

KSP reads `@TriApi` interfaces and generates two things:

1. A Kotlin RPC adapter registered in the runtime.
2. A TypeScript client with matching methods, parameters, and return types.

```kotlin
@TriApi
public interface AppApi {
    public suspend fun hello(name: String): Greeting
}
```

```ts
import { tri } from "./tri/generated";

const greeting = await tri.app.hello("Tri");
```

## Next steps

- [Get started](/guide/getting-started)
- [Understand the architecture](/guide/architecture)
- [Configure the Gradle plugin](/guide/gradle-plugin)
