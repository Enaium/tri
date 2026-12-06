# AGENTS.md

This file is the maintainer and AI-agent guide for Tri. It contains the detailed design, build,
verification, and API notes that are intentionally kept out of `README.md`.

## Rules

### 1. Write Clear, Meaningful Comments

- All code MUST have clear, concise comments explaining *why* something is done, not just *what*.
- Complex logic, non-obvious workarounds, and IntelliJ platform integration points MUST be commented.
- Keep comments up-to-date with code changes -- stale comments are worse than no comments.

### 2. AI-Generated Code Must Add the AI Collaborator

- Any PR or commit that includes AI-generated or AI-assisted code MUST add the appropriate AI collaborator to the commit message using the standard `Co-authored-by:` trailer.
- **Agent with its own built-in model:** the Agent decides who to list as the collaborator.
- **Agent with a custom/external model:** list the **model's** name and email, not the Agent's.
  - Example: Claude Code configured with DeepSeek → `Co-authored-by: DeepSeek <noreply@deepseek.com>`, NOT `Co-authored-by: Claude <noreply@anthropic.com>`.

### 3. Git Workflow

- **Sync via rebase:** MUST use `git rebase` (not `git merge`) when synchronizing with the upstream branch to keep a linear history.
- **Squash related commits:** Changes for the same feature or fix MUST be squashed into a single commit before merging.
- **PR branch from latest upstream:** When submitting a PR, MUST create the feature branch from the latest commit on the upstream repository's main branch (`git rebase upstream/main`), not from a stale local state.
- **Separate PRs for separate features:** Each independent feature or fix MUST be submitted as its own PR. When a previous PR has not yet been merged, the next feature branch MUST still be created from the latest commit on `upstream/main` -- NOT continued from the previous PR's branch. This avoids hidden dependencies between PRs and keeps each review clean.

---

## Project Guide

### Overview

Tri is a lightweight Kotlin Multiplatform "Tauri" for native applications. Kotlin owns business
logic and native capabilities. The interface can be built with any web frontend, and Tri connects
the two through a typed RPC/event layer.

Tri does not implement a WebView, a browser engine, or a bundler. It reuses:

- `saucer-kmp` for desktop JVM and Kotlin/Native;
- `androidx.webkit` on Android;
- `WKWebView` on iOS.

The framework unifies only the parts that must be consistent across platforms:

- **Resources:** one path and MIME model, translated by each adapter into the platform response.
- **Communication:** one JSON RPC/event protocol, transported by each adapter.
- **Build integration:** KSP generates Kotlin adapters; the Gradle plugin generates TypeScript,
  builds the frontend, and wires `cn.enaium.embedresource`.

The current version is `0.1.0`.

### Architecture

```mermaid
flowchart LR
    subgraph Web["Web frontend"]
        App["Any built web app"]
        TS["Generated TypeScript client"]
    end

    subgraph Common["Kotlin common"]
        Bridge["TriBridge<br/>protocol and handshake"]
        RPC["TriRpcRouter"]
        Events["TriEventBus"]
        Resources["TriResourceManager"]
    end

    subgraph Platforms["Platform adapters"]
        Desktop["saucer-kmp<br/>custom scheme"]
        Android["WebViewAssetLoader<br/>WebMessageListener"]
        IOS["WKURLSchemeHandler<br/>WKScriptMessageHandler"]
    end

    App --> TS
    TS -->|"invoke / emit"| Bridge
    Bridge --> RPC
    Bridge --> Events
    Events -->|"event"| TS
    Desktop --> Bridge
    Android --> Bridge
    IOS --> Bridge
    Desktop --> Resources
    Android --> Resources
    IOS --> Resources
```

The key constraint is that `tri-core` never imports saucer, Android, or WebKit. Platform-specific
behavior belongs in `tri-desktop`, `tri-android`, and `tri-ios`. Application-specific native code
belongs in the examples or in the consuming application.

### Why Window Is Not in commonMain

Desktop has `Application -> Window -> WebView`. Android has `Activity -> WebView`. iOS has
`UIViewController -> WKWebView`. A common `Window` abstraction would force mobile platforms to
implement an object that has no platform meaning.

Therefore:

- Common code contains `TriRuntime`, `TriWebView`, `TriResourceManager`, `TriRpcRouter`, and
  `TriEventBus`.
- Window title, icon, size, transparency, menus, and tray behavior live in desktop-specific
  configuration.
- Activities, view controllers, manifests, and asset catalogs remain under application control.

Window icons and application icons are different concerns. Desktop window icons are runtime
configuration. Android application icons come from the manifest/resources, and iOS icons come from
an asset catalog. The Gradle plugin must not fake them at runtime.

### Modules

| Module | Responsibility |
| --- | --- |
| `tri-annotations` | `@TriApi` |
| `tri-core` | Resources, RPC, events, JS bootstrap, `TriBridge`, `TriRuntime` |
| `tri-desktop` | saucer-kmp JVM and Kotlin/Native adapter: window, custom scheme, messaging |
| `tri-android` | `WebViewAssetLoader` + `WebMessageListener`, `TriAndroidActivity` |
| `tri-ios` | `WKURLSchemeHandler` + `WKScriptMessageHandler`, `TriIosWebView` |
| `tri-codegen` | Schema model, merge logic, TypeScript generator |
| `tri-ksp` | Scans `@TriApi`, generates Kotlin adapters and schema |
| `tri-gradle-plugin` | Merges schema, builds frontend, generates TypeScript, coordinates embedding |

The root build includes `examples` as a composite build. Examples keep their own settings and
plugin/dependency catalog so that the framework and example builds remain independent.

### Examples

| Path | Frontend | Purpose |
| --- | --- | --- |
| `examples/basic` | Vue 3 + Vite | Type-system demonstration, nested/generic/sealed/value-class models, full RPC, events, error UI |
| `examples/todo` | React 19 + Vite | In-memory todo CRUD driven by Kotlin RPC and events |

Each example follows this structure:

```text
examples/basic
├── api/            @TriApi interfaces, no embed, no frontend
├── app/            commonMain + desktopMain + Android/iOS + frontend
├── androidApp/     Android application shell (manifest and packaging only)
└── iosApp/         UIKit scene shell + XCUITest (XcodeGen project)
```

The `api` and `app` modules target `jvm`, `macosArm64`, `linuxX64`, `linuxArm64`, `mingwX64`,
Android, `iosArm64`, and `iosSimulatorArm64`. `androidApp` is a real Android application shell.
`iosApp` is a UIKit scene shell with a static Kotlin framework and Xcode UI tests.

Examples use a dedicated catalog at `examples/gradle/libs.versions.toml`. Plugins and dependencies
must be referenced through `alias(libs.plugins.*)` and `libs.tri.*` rather than hard-coded versions.

The root `settings.gradle.kts` includes the examples composite:

```kotlin
includeBuild("examples")
```

Publishing a brand-new framework version has a bootstrap step: examples resolve the
`cn.enaium.tri` Gradle plugin before the new version exists in a repository. Publish with the
examples composite disabled first:

```bash
./gradlew -Ptri.excludeExamples publishToMavenLocal
```

After that, normal builds and IDE sync can include examples again.

### Publishing

Every publishable module applies `com.vanniktech.maven.publish` and publishes to Maven Central
under `cn.enaium.tri:<module>:<version>`; the Gradle plugin also publishes its marker. The plugin
supplies POM metadata, sources, javadoc, Gradle module metadata, and GPG signatures.

Use the same credentials as the other Enaium projects from `~/.gradle/gradle.properties`:

```properties
mavenCentralUsername=...
mavenCentralPassword=...
signing.keyId=...
signing.password=...
signing.secretKeyRingFile=...
```

CI may provide the equivalents through `ORG_GRADLE_PROJECT_mavenCentralUsername`,
`ORG_GRADLE_PROJECT_mavenCentralPassword`, `ORG_GRADLE_PROJECT_signingInMemoryKey`, and
`ORG_GRADLE_PROJECT_signingInMemoryKeyPassword`.

```bash
# Local verification, including signatures and javadoc/sources artifacts.
./gradlew publishToMavenLocal

# Upload all modules to the Central Portal; publishingType is automaticRelease.
./gradlew -Ptri.excludeExamples publishToMavenCentral
```

Release with `-Ptri.excludeExamples` when the examples composite would otherwise resolve the Gradle
plugin version that is being published for the first time.

### Cross-compiling Linux arm64

Kotlin/Native does not support `linux-aarch64` as a host, so a Linux arm64 native executable
cannot be built on the arm64 Linux machine itself. It can be cross-linked from a supported host
(macOS arm64 in this repository's setup) when given a Linux aarch64 sysroot.

The sysroot must contain the target's WebKitGTK 6.0, GTK4, libadwaita, libc, libstdc++, and libgcc
libraries under `<sysroot>/usr/lib64`. The examples accept the sysroot as a Gradle property; without
it, normal builds are unchanged.

```bash
cd examples

../gradlew :basic:app:linkDebugExecutableLinuxArm64 \
  -Ptri.linuxArm64Sysroot=/path/to/linux-aarch64-sysroot

../gradlew :todo:app:linkDebugExecutableLinuxArm64 \
  -Ptri.linuxArm64Sysroot=/path/to/linux-aarch64-sysroot
```

Outputs:

```text
examples/basic/app/build/bin/linuxArm64/debugExecutable/app.kexe
examples/todo/app/build/bin/linuxArm64/debugExecutable/app.kexe
```

The Kotlin/Native linker still emits a `libcrypt.so.1` dependency. Fedora 44 only provides
`libcrypt.so.2`, so a compatibility symlink or an equivalent `LD_LIBRARY_PATH` entry is required at
runtime.

### Quick Start

Requirements: JDK 21, Node/npm, Xcode and XcodeGen for iOS, and the Android SDK for Android.

```bash
./gradlew publishToMavenLocal

cd examples
../gradlew :basic:app:jvmRun
../gradlew :todo:app:jvmRun

../gradlew :basic:app:runDebugExecutableMacosArm64
../gradlew :todo:app:runDebugExecutableMacosArm64

../gradlew :basic:androidApp:assembleDebug
../gradlew :todo:androidApp:assembleDebug
```

Native macOS executables:

```text
examples/basic/app/build/bin/macosArm64/debugExecutable/app.kexe
examples/todo/app/build/bin/macosArm64/debugExecutable/app.kexe
```

Android APKs:

```text
examples/basic/androidApp/build/outputs/apk/debug/androidApp-debug.apk
examples/todo/androidApp/build/outputs/apk/debug/androidApp-debug.apk
```

iOS frameworks and simulator tests:

```bash
(cd examples && ../gradlew :basic:app:linkDebugFrameworkIosSimulatorArm64 \
  :todo:app:linkDebugFrameworkIosSimulatorArm64)

(cd examples/basic/iosApp && xcodegen generate && \
  xcodebuild test -project BasicApp.xcodeproj -scheme BasicApp \
  -destination 'platform=iOS Simulator,name=iPhone 17' \
  -derivedDataPath build CODE_SIGNING_ALLOWED=NO)

(cd examples/todo/iosApp && xcodegen generate && \
  xcodebuild test -project TodoApp.xcodeproj -scheme TodoApp \
  -destination 'platform=iOS Simulator,name=iPhone 17' \
  -derivedDataPath build CODE_SIGNING_ALLOWED=NO)
```

### Resources

```kotlin
fun interface TriResourceProvider {
    fun get(path: String): TriResource?
}

class TriResource(val bytes: ByteArray, val mimeType: String? = null)

val runtime = TriRuntime(
    config = TriConfig(entry = "index.html"),
    resources = TriResourceProvider.fromResources(Resources.paths, Resources::readBytes),
)
```

`TriResourceManager` applies consistent rules:

| Rule | Behavior |
| --- | --- |
| `/` | Maps to `TriConfig.entry` |
| Extensionless path | SPA fallback to the entry document (`spaFallback = false` disables it) |
| Missing path with an extension | 404, never fallback |
| MIME | Derived from the extension unless the provider supplies one |
| Path safety | Rejects `..`, NUL bytes, and invalid percent encoding |
| Query/fragment | Ignored while resolving |

Platform adapters:

- Desktop: `tri://localhost/index.html` through `Webview.handleScheme`.
- Android: `https://appassets.androidplatform.net/index.html` through `WebViewAssetLoader`.
- iOS: `tri://localhost/index.html` through `WKURLSchemeHandler`.

### RPC

Kotlin side:

```kotlin
runtime.rpc.register("math.add") { args ->
    val values = args.jsonArray
    JsonPrimitive(values[0].jsonPrimitive.int + values[1].jsonPrimitive.int)
}
```

JavaScript side:

```ts
const sum = await tri.invoke<number>("math.add", [2, 3]);
```

Errors are structured:

```json
{
  "v": 1,
  "type": "error",
  "id": "js-1",
  "error": { "code": "DEMO_FAILURE", "message": "This error was thrown by Kotlin" }
}
```

The bridge catches handler failures, maps `TriRpcException` to a structured error, and keeps
pending responses ordered through the serialized runtime scope.

### Events

```kotlin
runtime.events.emit("tick", JsonPrimitive(1))
runtime.events.on("from-vue") { payload -> println(payload) }
```

```ts
const off = tri.listen<number>("tick", count => console.log(count));
tri.emit("from-vue", { message: "hello" });
off();
```

Events emitted before the JavaScript handshake are buffered. The bridge sends them after it
receives the `ready` message.

### Platform Entry Points

Desktop:

```kotlin
fun main() {
    val runtime = TriRuntime(
        config = TriConfig(debug = true),
        resources = TriResourceProvider.fromResources(Resources.paths, Resources::readBytes),
    )

    TriDesktopApplication(
        runtime = runtime,
        config = TriDesktopConfig(title = "Tri + Vue", width = 1100, height = 760),
    ).run {
        AppApiTriAdapter.register(rpc, AppApiImpl())
    }
}
```

The desktop adapter is available for JVM and Kotlin/Native. macOS JVM requires
`-XstartOnFirstThread` (configured by the examples). Native executables do not.

Android uses `TriAndroidActivity` for WebView lifecycle and exposes `configureWindow()` for
application-specific native window code:

```kotlin
class BasicActivity : ImmersiveTriActivity() {
    override fun createRuntime(): TriRuntime = TriRuntime(
        config = TriConfig(debug = true, entry = "index.html"),
        resources = provider,
    )

    override fun configure(runtime: TriRuntime) {
        runtime.installBasic()
    }
}
```

The example-only `ImmersiveTriActivity` implements fullscreen with `WindowCompat`,
`WindowInsetsControllerCompat`, and display-cutout handling. That code deliberately lives in
`examples`, not in `tri-android`, to demonstrate that native platform customization remains
available. The Android application manifests use `NoActionBar.Fullscreen` themes.

iOS uses a UIKit scene shell:

```kotlin
val runtime = TriRuntime(config = TriConfig(debug = true), resources = provider)
val webView = TriIosWebView(viewController, runtime.config, runtime.resources)

AppApiTriAdapter.register(runtime.rpc, AppApiImpl())
runtime.start(webView)
```

The example `iosApp` calls `IosKt.startIos(viewController:)` from `viewDidAppear`. Fullscreen is
implemented in the Swift shell (`UIStatusBarHidden`, `prefersStatusBarHidden`,
`prefersHomeIndicatorAutoHidden`, `persistentSystemOverlays(.hidden)`), and the web entry uses
`viewport-fit=cover` so the page background reaches the safe-area edges.

KSP-generated adapters belong to a concrete compilation target. Register them in
`macosMain`/`androidMain`/`iosMain` or a platform-specific source set, never in `commonMain`. Use an
`expect fun TriRuntime.registerGeneratedApis()` helper when common code needs to call registration.

### API Declarations and TypeScript

```kotlin
@TriApi
interface AppApi {
    suspend fun hello(name: String): Greeting
    suspend fun stats(): SystemStats
    suspend fun fail()
}

@Serializable
data class Greeting(val message: String, val platform: String)
```

KSP generates:

```kotlin
public object AppApiTriAdapter : TriApiAdapter<AppApi> {
    override fun register(registry: TriRpcRegistry, api: AppApi) {
        registry.register("AppApi.hello") { args ->
            val __args = args as? JsonArray ?: throw TriRpcException(...)
            val __arg0: kotlin.String = TriJson.decodeArgument(__args, 0)
            TriJson.encode(api.hello(__arg0))
        }
        // ...
    }
}
```

The Gradle plugin generates a self-contained TypeScript client:

```ts
export interface Greeting {
    message: string;
    platform: string;
}

export interface AppApi {
    hello(name: string): Promise<Greeting>;
    stats(): Promise<SystemStats>;
    fail(): Promise<void>;
}

export const tri = {
    // invoke / emit / listen / once / setTimeout / platform
    app: {
        hello(name: string): Promise<Greeting> {
            return runtime().invoke<Greeting>("AppApi.hello", [name]);
        },
        // ...
    } as AppApi,
};
```

### Type Mapping

| Kotlin | TypeScript |
| --- | --- |
| `String`, `Char` | `string` |
| `Boolean` | `boolean` |
| `Int`, `Long`, `Short`, `Byte`, `Float`, `Double` | `number` |
| `UInt`, `ULong`, `UShort`, `UByte` | `number` |
| `Unit` as a method return | `void` |
| `Unit` in a nested type | `Record<string, never>` |
| `T?` | `T \| null` |
| `List<T>`, `Set<T>`, `Collection<T>`, `Iterable<T>`, `Array<T>` | `T[]` |
| `ByteArray` and numeric arrays | `number[]` |
| `CharArray` | `string[]` |
| `Map<K, V>` | `Record<string, V>` |
| `Pair<A, B>` | `{ first: A; second: B }` |
| `Triple<A, B, C>` | `{ first: A; second: B; third: C }` |
| `kotlin.time.Duration`, `kotlin.uuid.Uuid` | `string` |
| `kotlinx.datetime.*` | `string` |
| `JsonElement` | `JsonValue` |
| `JsonObject` / `JsonArray` / `JsonPrimitive` / `JsonNull` | Corresponding JSON types |
| `@Serializable` class or object | `interface` |
| Nested `@Serializable` class | Flattened as `Outer_Inner` |
| Generic `@Serializable` class | `interface Page<T>`, with recursive type substitution |
| Type alias | Expanded; generic aliases substitute their arguments |
| Inherited `@Serializable` properties | Included in the subclass interface |
| enum | String-literal union, honoring `@SerialName` |
| sealed class or interface | Discriminated union: `({ type: "..." } & Variant)` |
| value class | Unwrapped to its underlying type |
| `JsonValue` | `string \| number \| boolean \| null \| JsonValue[] \| { [key: string]: JsonValue }` |

Nested generics, `List<Map<String, List<User?>>>`, recursive models such as
`TreeNode.children`, generic superclasses such as `StringRecord : GenericBase<String>`, and
generic type aliases are covered. Sealed types honor `@JsonClassDiscriminator`; variant tags use
`@SerialName` when present, otherwise the subtype's qualified name.

Known generation limits:

- `@TriApi` interfaces and RPC methods cannot declare type parameters, because a single RPC
  method name must resolve to one concrete serializer.
- Generic sealed types support direct mapping from variant parameters to base parameters. If a
  base parameter is wrapped in `List`, `Map`, or another type, unmatched variant parameters
  generate `unknown`.
- Custom `@Serializable(with = ...)` and `@Contextual` serializers cannot be inferred from the
  Kotlin type. Generated TypeScript follows Kotlin properties.
- Top-level types with the same simple name in different packages cause a TypeScript name
  collision and fail the build. Nested types use `Outer_Inner` to avoid this.

`Long` maps to `number`. If values can exceed JavaScript's safe integer range, use `String` in the
DTO.

### Gradle Plugin

```kotlin
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.ksp)
    alias(libs.plugins.embedresource)
    alias(libs.plugins.tri)
}

tri {
    generateTypesFrom(":basic:api")
    frontend {
        directory.set(layout.projectDirectory.dir("src/commonMain/vue"))
        distDirectory.set(layout.projectDirectory.dir("src/commonMain/resources"))
        typescriptFile.set(
            layout.projectDirectory.file("src/commonMain/vue/src/tri/generated.ts")
        )
        packageManager.set("npm") // npm / pnpm / yarn / bun
        installDependencies.set(true)
    }
}
```

Tasks:

- `triInstallFrontend` installs dependencies and treats `node_modules` as an output.
- `generateTriTypeScript` depends on the API module's KSP task, merges schema, and writes TS.
- `triBuildFrontend` runs `npm run build` or the configured package-manager command.
- `embedResources` is ordered after `triBuildFrontend` and embeds the dist directory.
- `ProcessResources` tasks depend on the frontend build to avoid implicit dependency errors.

### Why the API Module Is Separate

`cn.enaium.embedresource` adds generated Kotlin sources to `commonMain`. Keeping the API in the
same module as the embedded frontend creates a task cycle:

```text
embedResources -> triBuildFrontend -> generateTriTypeScript -> kspKotlinJvm -> embedResources
```

Putting `@TriApi` in a module without embed breaks the cycle:

```text
:basic:api:kspKotlinJvm
        |
        v
:basic:app:generateTriTypeScript
        |
        v
:basic:app:triBuildFrontend
        |
        v
:basic:app:embedResources
```

`tri { generateTypesFrom(":basic:api") }` adds the API schema to the task inputs, depends on the API
module's KSP task, and reads only that target's `build/generated/ksp/<target>` directory.

The examples catalog is the single source of truth for example plugin and dependency versions.

### Known Limitations

- Desktop supports JVM and Kotlin/Native. The examples run on JVM and `macosArm64`; Linux targets
  compile but need a Linux host with GTK/GStreamer development libraries to link and run. MinGW
  compiles, but saucer's Windows native backend is bindings-only; use the JVM target on Windows.
- Android examples build APKs and have been installed and exercised on an Android 16 emulator
  (WebView 133). There is no instrumentation test suite.
- iOS examples have a UIKit scene shell and XCUITest coverage on an iPhone 17 simulator
  (iOS 27.2). Device archives, signing, and Release framework paths are not automated; the Xcode
  project currently points at the `iosSimulatorArm64` Debug framework.
- Native `.app` packaging and JVM `jpackage` packaging are not automated.
- RPC request cancellation and Kotlin-side timeouts are not implemented. The JS side defaults to a
  30-second timeout; use `tri.setDefaultTimeout(ms)` to change it.
- Resource caching only sends `no-cache`/`no-store`; ETag/304 handling is not implemented.
- Mobile installers are produced by the Android Gradle Plugin and Xcode. Tri only coordinates the
  frontend build and embedding steps.

### Verification

Framework checks:

```bash
./gradlew :tri-core:jvmTest :tri-codegen:test :tri-ksp:compileKotlin
./gradlew :tri-android:compileAndroidMain :tri-ios:compileKotlinIosSimulatorArm64
./gradlew :tri-desktop:compileKotlinJvm :tri-desktop:compileKotlinMacosArm64 \
  :tri-desktop:compileKotlinLinuxX64 :tri-desktop:compileKotlinMingwX64
```

Examples:

```bash
cd examples
../gradlew :basic:app:jvmTest :todo:app:jvmTest
../gradlew :basic:app:compileKotlinJvm :todo:app:compileKotlinJvm
../gradlew :basic:app:linkDebugExecutableMacosArm64 :todo:app:linkDebugExecutableMacosArm64
../gradlew :basic:app:compileKotlinLinuxX64 :todo:app:compileKotlinLinuxX64
../gradlew :basic:app:compileKotlinMingwX64 :todo:app:compileKotlinMingwX64
../gradlew :basic:app:compileKotlinIosSimulatorArm64 :todo:app:compileKotlinIosSimulatorArm64
../gradlew :basic:androidApp:assembleDebug :todo:androidApp:assembleDebug
```

Frontend type checks:

```bash
(cd examples/basic/app/src/commonMain/vue && \
  npx --no-install tsc --noEmit --strict --target ES2022 --module ESNext \
  --moduleResolution Bundler src/tri/generated.ts)

(cd examples/todo/app/src/commonMain/vue && npx --no-install tsc --noEmit)
```

iOS simulator tests:

```bash
(cd examples && ../gradlew :basic:app:linkDebugFrameworkIosSimulatorArm64 \
  :todo:app:linkDebugFrameworkIosSimulatorArm64)

(cd examples/basic/iosApp && xcodegen generate && \
  xcodebuild test -project BasicApp.xcodeproj -scheme BasicApp \
  -destination 'platform=iOS Simulator,name=iPhone 17' \
  -derivedDataPath build CODE_SIGNING_ALLOWED=NO)

(cd examples/todo/iosApp && xcodegen generate && \
  xcodebuild test -project TodoApp.xcodeproj -scheme TodoApp \
  -destination 'platform=iOS Simulator,name=iPhone 17' \
  -derivedDataPath build CODE_SIGNING_ALLOWED=NO)
```

Expected iOS test results:

```text
BasicUITests.testEventAndKotlinError passed
TodoUITests.testAddAndDeleteTodo passed
** TEST SUCCEEDED **
```

Expected Android emulator logs:

```text
tri-basic: RPC hello(Vue)
tri-basic: RPC stats()
tri-basic: event from Vue: mounted: user=Ada, page=1, ...

tri-todo: add("Buy milk")
tri-todo: toggle(1)
tri-todo: remove(1)
```

`TodoApiTest` covers add/toggle/remove and not-found errors. The examples' Android activities use
the example-only `ImmersiveTriActivity`; the iOS shell implements status-bar and home-indicator
hiding in Swift.
