# tri-plugin-opener

TypeScript client for the Tri `opener` plugin.

```ts
import { canOpen, openInApp, openUrl, openWithApp } from "tri-plugin-opener";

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
