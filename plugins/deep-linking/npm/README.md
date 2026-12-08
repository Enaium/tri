# tri-plugin-deep-linking

TypeScript client for the Tri `deep-linking` plugin.

```ts
import { handle, lastLink, onDeepLink } from "tri-plugin-deep-linking";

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

`schema.json` is generated from the Kotlin `@TriApi` interface. Regenerate it and
`src/generated.ts` from the repository root:

```bash
./gradlew :plugins:deep-linking:generatePluginNpm
```
