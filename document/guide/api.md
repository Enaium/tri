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
