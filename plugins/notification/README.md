# @enaium/tri-plugin-notification

TypeScript client for the Tri `notification` plugin.

## Installation

[![Maven Central](https://img.shields.io/maven-central/v/cn.enaium.tri/tri-plugin-notification?label=Maven%20Central)](https://central.sonatype.com/artifact/cn.enaium.tri/tri-plugin-notification)
[![npm](https://img.shields.io/npm/v/@enaium/tri-plugin-notification?label=npm)](https://www.npmjs.com/package/@enaium/tri-plugin-notification)

Kotlin runtime artifact (replace `<version>` with the badge version):

```kotlin
implementation("cn.enaium.tri:tri-plugin-notification:<version>")
```

npm client:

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

The complete npm package, including `schema.json` and `src/generated.ts`, is generated into
`build/tri/npm` from the Kotlin `@TriApi` interface. Regenerate it from the repository root:

```bash
./gradlew :plugins:notification:generatePluginNpm
```
