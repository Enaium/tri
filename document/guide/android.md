---
title: Android WebView Strategy
description: Choose between the system WebView and an opt-in GeckoView engine.
---

# Android WebView Strategy

`TriAndroidActivity` creates a `TriAndroidWebViewStrategy` through `createWebView`. The default is
`TriAndroidWebView`, which uses the Android system WebView, `WebViewAssetLoader`, and
`WebMessageListener`.

The optional `GeckoViewTriWebView` strategy uses Mozilla GeckoView. It is opt-in: `tri-android`
declares GeckoView as `compileOnly`, so it is absent from the published Maven metadata and from
consumers that do not add it.

## Add GeckoView

Use GeckoView 162 or newer; this strategy uses `WebExtension.MetaData.baseUrl`. GeckoView 162
requires `minSdk 26` and `compileSdk 37`; raise the application values accordingly.

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://maven.mozilla.org/maven2")
    }
}
```

```kotlin
// app/build.gradle.kts
dependencies {
    implementation("org.mozilla.geckoview:geckoview:<geckoview-version>") // universal ABI package
}
```

## Package the WebExtension assets

`tri-android` ships the extension manifest and loader under `assets/tri-gecko/`. Copy the built
frontend into the same APK asset directory:

```kotlin
// Android application module
val triGeckoAssetsDir = layout.buildDirectory.dir("generated/tri-gecko-assets").get().asFile
val triGeckoAssets by tasks.registering(Copy::class) {
    from(rootProject.file("app/src/commonMain/resources")) // frontend dist
    into(triGeckoAssetsDir.resolve("tri-gecko"))
}

android.sourceSets["main"].assets.srcDir(triGeckoAssetsDir)
tasks.named("preBuild") { dependsOn(triGeckoAssets) }
```

The resulting APK contains:

```text
assets/tri-gecko/manifest.json
assets/tri-gecko/tri-loader.html
assets/tri-gecko/tri-loader.js
assets/tri-gecko/tri-host.js
assets/tri-gecko/index.html
assets/tri-gecko/assets/...
```

Do not replace the supplied `manifest.json`, `tri-loader.js`, or `tri-host.js`. GeckoView loads
`tri-loader.html` from the extension; the loader receives the native bootstrap, injects it as an
inert JSON block together with `tri-host.js`, and then writes `index.html`. The host installs the
bootstrap synchronously before the application module scripts run, so `window.tri` is available
during frontend startup.

## Select the strategy

```kotlin
class MainActivity : TriAndroidActivity() {
    override fun createRuntime(): TriRuntime = ...

    override fun createWebView(runtime: TriRuntime): TriAndroidWebViewStrategy =
        GeckoViewTriWebView(this, runtime.config)
}
```

Keep the system WebView by not overriding `createWebView`.

## How it works

- `WebExtensionController.ensureBuiltIn` installs `assets/tri-gecko/`.
- `WebExtension.MetaData.baseUrl` gives the extension root URL.
- `tri-loader.js` connects to native through a WebExtension message port, receives the Tri
  bootstrap from Kotlin, evaluates it, then loads `index.html`.
- Kotlin-to-JavaScript messages use port `eval` messages; JavaScript-to-Kotlin messages use port
  `data` messages.
- The extension page's CSP allows `unsafe-eval`, which is required for the bootstrap/eval bridge.
- `NavigationDelegate` supplies back-history state, and a prompt delegate shows JavaScript alerts.

## Limitations

- The frontend must be packaged as APK extension assets; the in-memory `TriResourceManager` is not
  used by this strategy.
- `devServerUrl` is not supported in WebExtension mode.
- Built-in WebExtension URLs have a `moz-extension://` origin. Use an APK asset copy of any
  resources referenced by absolute paths.
- `GeckoViewContentProtocolHandler` is an internal Gecko `content://` component, not a public
  custom-protocol API; assets are loaded through the WebExtension instead.
- GeckoView packaging size is substantially larger than the system WebView.
