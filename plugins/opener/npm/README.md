# @enaium/tri-plugin-opener

TypeScript client for the Tri `opener` plugin.

## Installation

Maven Central: [cn.enaium.tri:tri-plugin-opener](https://central.sonatype.com/artifact/cn.enaium.tri/tri-plugin-opener)

```kotlin
implementation("cn.enaium.tri:tri-plugin-opener:0.1.0")
```

[npm package](https://www.npmjs.com/package/@enaium/tri-plugin-opener):

```bash
npm install @enaium/tri-plugin-opener
```

```ts
import { canOpen, openInApp, openUrl, openWithApp } from "@enaium/tri-plugin-opener";

if (await canOpen("https://example.com")) {
  await openUrl("https://example.com");
}

await openInApp("https://example.com");
await openWithApp("mailto:hello@example.com", "EMAIL");
await openWithApp("https://example.com", "CUSTOM", "com.example.app");
```

The package uses the global `tri` runtime attached by Tri. The Kotlin plugin must be installed in
the Tri runtime. `CUSTOM` hints are Android-only; other platforms fall back to the default handler.

`schema.json` is generated from the Kotlin `@TriApi` interface. Regenerate it and
`src/generated.ts` from the repository root:

```bash
./gradlew :plugins:opener:generatePluginNpm
```
