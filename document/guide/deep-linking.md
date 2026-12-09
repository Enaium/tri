---
title: Deep Linking Plugin
description: Receive, parse, and replay deep links in Tri.
---

# Deep Linking Plugin

The `deep-linking` plugin exposes incoming URI links to JavaScript and emits them as events. It is
backed by `io.github.mobilebytelabs:cmp-deep-link`.

## Dependencies

Kotlin runtime artifact:

```kotlin
commonMain.dependencies {
    implementation("cn.enaium.tri:tri-plugin-deep-linking:0.1.0")
}
```

npm client:

```bash
npm install @enaium/tri-plugin-deep-linking
```

## Install in the runtime

```kotlin
runtime.plugins.install(DeepLinkingPlugin())
```

Android receives links automatically through cmp-deep-link's ContentProvider and
`ComponentActivity` lifecycle callbacks. Other platforms forward links from their normal entry
points:

```kotlin
// Desktop: main(args)
DeepLinkHandler.handleLaunchArgs(args)
```

```swift
// iOS: AppDelegate or SwiftUI .onOpenURL
DeepLinkAppleHelper.shared.handleUrl(url: url.absoluteString)
```

You can also call `handle(uri)` from JavaScript when the application already has the URI.

## API

```ts
import { clear, handle, lastLink, onDeepLink } from "@enaium/tri-plugin-deep-linking";

const unsubscribe = onDeepLink((link) => {
  console.log(link.scheme, link.host, link.path, link.queryParams);
});

// Cold start: a link can arrive before the webview is ready.
console.log(await lastLink());

// Manual intake or replay.
await handle("myapp://product/42?ref=banner");
await clear();
unsubscribe();
```

| Method | Result |
| --- | --- |
| `handle(uri)` | parses the URI and publishes it |
| `lastLink()` | latest link, including a cold-start link |
| `clear()` | clears the latest link |

Each link is also emitted as `plugin.deep-linking.link`. The plugin replays the latest link during
installation, so listeners do not lose a link delivered before the webview connected.

`DeepLinkInfo` contains `raw`, `scheme`, `host`, `path`, `pathSegments`, `queryParams`, `fragment`,
and an ISO-8601 `timestamp`.

## Platform setup

- **Android** — declare the intent filters for your scheme or host in the application manifest.
  `TriAndroidActivity` is a `ComponentActivity`, so cmp-deep-link can attach its lifecycle
  callbacks automatically.
- **iOS** — forward the URL from `application(_:open:options:)`, a SwiftUI `.onOpenURL` handler, or
  a Universal Link callback.
- **JVM and Kotlin/Native desktop** — call `handleLaunchArgs(args)` at startup and configure the
  operating system association in the packaged application.
- **JavaScript-originated links** — call `handle(uri)` directly; no OS setup is needed.
