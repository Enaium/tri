# tri-plugin-notification

TypeScript client for the Tri `notification` plugin.

```ts
import {
  isPermissionGranted,
  requestPermission,
  sendNotification,
} from "tri-plugin-notification";

let granted = await isPermissionGranted();
if (!granted) {
  granted = (await requestPermission()) === "GRANTED";
}
if (granted) {
  await sendNotification({
    title: "Build finished",
    body: "All targets compiled successfully.",
  });
}
```

The package uses the global `tri` runtime attached by Tri. The Kotlin plugin must be installed in
the Tri runtime.

Android 13+ and iOS may ask for permission. Linux desktop notifications require `notify-send`
from `libnotify-bin`; Windows uses a PowerShell toast; JVM desktop uses the AWT system tray.

`schema.json` is generated from the Kotlin `@TriApi` interface. Regenerate it and
`src/generated.ts` from the repository root:

```bash
./gradlew :plugins:notification:generatePluginNpm
```
