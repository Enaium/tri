# @enaium/tri-plugin-opener

TypeScript client for the Tri `opener` plugin.

## Installation

[![Maven Central](https://img.shields.io/maven-central/v/cn.enaium.tri/tri-plugin-opener?label=Maven%20Central)](https://central.sonatype.com/artifact/cn.enaium.tri/tri-plugin-opener)
[![npm](https://img.shields.io/npm/v/@enaium/tri-plugin-opener?label=npm)](https://www.npmjs.com/package/@enaium/tri-plugin-opener)

Kotlin runtime artifact (replace `<version>` with the badge version):

```kotlin
implementation("cn.enaium.tri:tri-plugin-opener:<version>")
```

npm client:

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

The complete npm package, including `schema.json` and `src/generated.ts`, is generated into
`build/tri/npm` from the Kotlin `@TriApi` interface. Regenerate it from the repository root:

```bash
./gradlew :plugins:opener:generatePluginNpm
```
