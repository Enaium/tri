# @enaium/tri-plugin-notification

TypeScript client for the Tri `notification` plugin.

## Installation

Maven Central: [cn.enaium.tri:tri-plugin-notification](https://central.sonatype.com/artifact/cn.enaium.tri/tri-plugin-notification)

```kotlin
implementation("cn.enaium.tri:tri-plugin-notification:0.1.0")
```

[npm package](https://www.npmjs.com/package/@enaium/tri-plugin-notification):

```bash
npm install @enaium/tri-plugin-notification
```

```ts
import {
  isPermissionGranted,
  requestPermission,
  sendNotification,
} from "@enaium/tri-plugin-notification";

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
