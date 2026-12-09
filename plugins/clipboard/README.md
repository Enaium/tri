# @enaium/tri-plugin-clipboard

TypeScript client for the Tri `clipboard` plugin.

## Installation

[![Maven Central](https://img.shields.io/maven-central/v/cn.enaium.tri/tri-plugin-clipboard?label=Maven%20Central)](https://central.sonatype.com/artifact/cn.enaium.tri/tri-plugin-clipboard)
[![npm](https://img.shields.io/npm/v/@enaium/tri-plugin-clipboard?label=npm)](https://www.npmjs.com/package/@enaium/tri-plugin-clipboard)

Kotlin runtime artifact (replace `<version>` with the badge version):

```kotlin
implementation("cn.enaium.tri:tri-plugin-clipboard:<version>")
```

npm client:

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

The complete npm package, including `schema.json` and `src/generated.ts`, is generated into
`build/tri/npm` from the Kotlin `@TriApi` interface. Regenerate it from the repository root:

```bash
./gradlew :plugins:clipboard:generatePluginNpm
```

The Gradle task copies this module's `README.md` into the package and validates the project
version before writing the client. `npmBuild` is a TypeScript compile only; it does not regenerate
code.
