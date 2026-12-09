# @enaium/tri-plugin-fs

TypeScript client for the Tri `fs` plugin.

## Installation

[![Maven Central](https://img.shields.io/maven-central/v/cn.enaium.tri/tri-plugin-fs?label=Maven%20Central)](https://central.sonatype.com/artifact/cn.enaium.tri/tri-plugin-fs)
[![npm](https://img.shields.io/npm/v/@enaium/tri-plugin-fs?label=npm)](https://www.npmjs.com/package/@enaium/tri-plugin-fs)

Kotlin runtime artifact (replace `<version>` with the badge version):

```kotlin
implementation("cn.enaium.tri:tri-plugin-fs:<version>")
```

npm client:

```bash
npm install @enaium/tri-plugin-fs
```

```ts
import {
  delete as deleteFile,
  info,
  openDirectoryPicker,
  openFilePicker,
  openFileSaver,
  readString,
  releaseRoot,
  walk,
  writeString,
} from "@enaium/tri-plugin-fs";

await writeString("notes/hello.txt", "hello");
await writeString("notes/hello.txt", " world", true);
const text = await readString("notes/hello.txt");
const entry = await info("notes/hello.txt");

const [picked] = await openFilePicker("FILE", ["txt"], "SINGLE");
if (picked) {
  const contents = await readString(picked.path, picked.root);
  await releaseRoot(picked.root);
}

const root = await openDirectoryPicker();
if (root) {
  const files = await walk("", null, root.id);
  await releaseRoot(root.id);
}

const saved = await openFileSaver("notes.txt", "txt");
if (saved) await writeString(saved.path, text, null, null, saved.root);

await deleteFile("notes/hello.txt");
```

The package uses the global `tri` runtime attached by Tri; no client factory is needed. The Kotlin
plugin must be installed in the Tri runtime. The built-in roots are `files` and `cache`; pickers
return opaque `picked-*` roots and root-relative file paths.

The complete npm package, including `schema.json` and `src/generated.ts`, is generated into
`build/tri/npm` from the Kotlin `@TriApi` interface. Regenerate it from the repository root:

```bash
./gradlew :plugins:fs:generatePluginNpm
```

The Gradle task copies this module's `README.md` into the package and validates the project
version before writing the client. `npmBuild` is a TypeScript compile only; it does not regenerate
code.
