# @enaium/tri-plugin-clipboard

TypeScript client for the Tri `clipboard` plugin.

## Installation

Maven Central: [cn.enaium.tri:tri-plugin-clipboard](https://central.sonatype.com/artifact/cn.enaium.tri/tri-plugin-clipboard)

```kotlin
implementation("cn.enaium.tri:tri-plugin-clipboard:0.1.0")
```

[npm package](https://www.npmjs.com/package/@enaium/tri-plugin-clipboard):

```bash
npm install @enaium/tri-plugin-clipboard
```

```ts
import { writeText, readText, hasText } from "@enaium/tri-plugin-clipboard";

await writeText("hello");
const text = await readText();
console.log(text, await hasText());
```

The package uses the global `tri` runtime attached by Tri. The Kotlin plugin must be installed in
the Tri runtime.

`schema.json` is generated from the Kotlin `@TriApi` interface. Regenerate it and
`src/generated.ts` from the repository root:

```bash
./gradlew :plugins:clipboard:generatePluginNpm
```

The Gradle task reads the KSP schema and validates the npm package version before writing the
client. `npmBuild` is a TypeScript compile only; it does not regenerate code.
