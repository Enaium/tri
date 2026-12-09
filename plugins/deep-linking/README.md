# @enaium/tri-plugin-deep-linking

TypeScript client for the Tri `deep-linking` plugin.

## Installation

[![Maven Central](https://img.shields.io/maven-central/v/cn.enaium.tri/tri-plugin-deep-linking?label=Maven%20Central)](https://central.sonatype.com/artifact/cn.enaium.tri/tri-plugin-deep-linking)
[![npm](https://img.shields.io/npm/v/@enaium/tri-plugin-deep-linking?label=npm)](https://www.npmjs.com/package/@enaium/tri-plugin-deep-linking)

Kotlin runtime artifact (replace `<version>` with the badge version):

```kotlin
implementation("cn.enaium.tri:tri-plugin-deep-linking:<version>")
```

npm client:

```bash
npm install @enaium/tri-plugin-deep-linking
```

```ts
import { handle, lastLink, onDeepLink } from "@enaium/tri-plugin-deep-linking";

const unsubscribe = onDeepLink((link) => {
  console.log(link.scheme, link.host, link.path, link.queryParams);
});

await handle("myapp://product/42?ref=banner");
console.log(await lastLink());
unsubscribe();
```

The package uses the global `tri` runtime attached by Tri. The Kotlin plugin must be installed in
the Tri runtime. `onDeepLink` listens for `plugin.deep-linking.link`; `lastLink` covers cold-start
links delivered before the webview connected.

The complete npm package, including `schema.json` and `src/generated.ts`, is generated into
`build/tri/npm` from the Kotlin `@TriApi` interface. Regenerate it from the repository root:

```bash
./gradlew :plugins:deep-linking:generatePluginNpm
```
