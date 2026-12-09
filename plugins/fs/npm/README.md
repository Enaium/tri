# @enaium/tri-plugin-fs

TypeScript client for the Tri `fs` plugin.

## Installation

Maven Central: [cn.enaium.tri:tri-plugin-fs](https://central.sonatype.com/artifact/cn.enaium.tri/tri-plugin-fs)

```kotlin
implementation("cn.enaium.tri:tri-plugin-fs:0.1.0")
```

[npm package](https://www.npmjs.com/package/@enaium/tri-plugin-fs):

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

`schema.json` is generated from the Kotlin `@TriApi` interface. Regenerate it and
`src/generated.ts` from the repository root:

```bash
./gradlew :plugins:fs:generatePluginNpm
```

The Gradle task reads the KSP schema and validates the npm package version before writing the
client. `npmBuild` is a TypeScript compile only; it does not regenerate code.
