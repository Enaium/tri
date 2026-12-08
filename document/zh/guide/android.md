---
title: Android WebView 策略
description: 在系统 WebView 与可选的 GeckoView 引擎之间选择。
---

# Android WebView 策略

`TriAndroidActivity` 通过 `createWebView` 创建 `TriAndroidWebViewStrategy`。默认实现是
`TriAndroidWebView`，使用 Android 系统 WebView、`WebViewAssetLoader` 和
`WebMessageListener`。

可选的 `GeckoViewTriWebView` 使用 Mozilla GeckoView。它是显式启用的：`tri-android` 以
`compileOnly` 声明 GeckoView，因此发布的 Maven 元数据和未添加 GeckoView 的使用方都不包含它。

## 添加 GeckoView

请使用 GeckoView 162 或更高版本，该策略依赖 `WebExtension.MetaData.baseUrl`。

GeckoView 162 要求 `minSdk 26` 和 `compileSdk 37`，请相应调整应用配置。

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

## 打包 WebExtension assets

`tri-android` 已在 `assets/tri-gecko/` 提供 extension manifest 和 loader。将构建好的前端复制到
同一个 APK asset 目录：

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

最终 APK 中包含：

```text
assets/tri-gecko/manifest.json
assets/tri-gecko/tri-loader.html
assets/tri-gecko/tri-loader.js
assets/tri-gecko/tri-host.js
assets/tri-gecko/index.html
assets/tri-gecko/assets/...
```

不要覆盖库提供的 `manifest.json`、`tri-loader.js` 或 `tri-host.js`。GeckoView 加载
`tri-loader.html`；loader 接收原生 bootstrap，将其作为惰性 JSON 块与 `tri-host.js` 注入，再写入
`index.html`。host 会在前端 module script 之前同步安装 bootstrap，因此应用启动时
`window.tri` 已存在。

## 启用策略

```kotlin
class MainActivity : TriAndroidActivity() {
    override fun createRuntime(): TriRuntime = ...

    override fun createWebView(runtime: TriRuntime): TriAndroidWebViewStrategy =
        GeckoViewTriWebView(this, runtime.config)
}
```

不覆写 `createWebView` 时继续使用系统 WebView。

## 工作原理

- `WebExtensionController.ensureBuiltIn` 安装 `assets/tri-gecko/`。
- `WebExtension.MetaData.baseUrl` 提供 extension 根 URL。
- `tri-loader.js` 通过 WebExtension message port 连接原生，接收 Kotlin 发来的 Tri bootstrap，
  执行后再加载 `index.html`。
- Kotlin 到 JavaScript 使用 port `eval` 消息；JavaScript 到 Kotlin 使用 port `data` 消息。
- extension 页面的 CSP 允许 `unsafe-eval`，bootstrap/eval bridge 需要它。
- `NavigationDelegate` 提供返回历史状态，prompt delegate 显示 JavaScript alert。

## 限制

- 前端必须作为 APK extension assets 打包；该策略不使用内存中的 `TriResourceManager`。
- WebExtension 模式不支持 `devServerUrl`。
- built-in WebExtension URL 的 origin 是 `moz-extension://`；绝对路径资源需要使用 APK asset
  副本。
- `GeckoViewContentProtocolHandler` 是 Gecko 内部的 `content://` 组件，不是公开的自定义协议
  API；资源通过 WebExtension 加载。
- GeckoView 会明显增加安装包体积。
