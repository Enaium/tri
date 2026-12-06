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
