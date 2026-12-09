---
title: Gradle Plugin
description: Frontend builds, TypeScript generation, and plugin packaging tasks.
---

# Gradle Plugin

The `cn.enaium.tri` plugin coordinates frontend builds, TypeScript generation, resource
embedding, desktop packaging, and plugin npm packaging. It is available from Maven Central and is
versioned independently from the framework runtime.

## Dependencies

[![Maven Central](https://img.shields.io/maven-central/v/cn.enaium.tri/tri-gradle-plugin?label=Maven%20Central)](https://central.sonatype.com/artifact/cn.enaium.tri/tri-gradle-plugin)

Gradle plugin ID: `cn.enaium.tri`

Maven artifact: `cn.enaium.tri:tri-gradle-plugin:<version>`

Replace `<version>` with the latest version shown by the badges.

## Apply the plugin

```kotlin
plugins {
    id("cn.enaium.tri") version "<version>"
}
```

When frontend resource embedding is used, also apply the embed-resource plugin:

```kotlin
plugins {
    id("cn.enaium.embedresource") version "1.1.1"
}
```

## Configuration

`generateTypesFrom` accepts a Gradle project path such as `":my-app:api"`. The API module must
apply KSP and depend on `cn.enaium.tri:tri-ksp:0.1.0`.

```kotlin
tri {
    generateTypesFrom(":my-app:api")
    frontend {
        directory.set(layout.projectDirectory.dir("src/commonMain/vue"))
        distDirectory.set(layout.projectDirectory.dir("src/commonMain/resources"))
        typescriptFile.set(
            layout.projectDirectory.file("src/commonMain/vue/src/tri/generated.ts")
        )
        packageManager.set("npm") // npm, pnpm, yarn, bun
        installDependencies.set(true)
    }
}
```

## Tasks

| Task | Purpose |
| --- | --- |
| `triInstallFrontend` | Installs frontend dependencies |
| `generateTriTypeScript` | Merges KSP schemas and writes TypeScript |
| `triBuildFrontend` | Builds the frontend into the configured dist directory |
| `embedResources` | Embeds the built assets through `cn.enaium.embedresource` |

`ProcessResources` and `embedResources` are ordered after the frontend build.

## Desktop packaging

Configure package metadata once; defaults come from the Gradle project:

```kotlin
tri {
    packaging {
        appName.set("Tri App")
        appId.set("com.example.tri")
        version.set("1.0.0")
        vendor.set("Example")
        description.set("A Tri desktop application")
        // icon defaults to the bundled Tri logo; override with icon.set(...)
        // mainClass.set("com.example.MainKt") // normally read from jvmRun
    }
}
```

Packaging tasks are registered only on the matching host OS. Per-target tasks such as
`triPackageDmgMacosArm64` are also available, and `triPackage` builds all installers available
on the current host.

| Task | Host | Purpose |
| --- | --- | --- |
| `triDistZip` | any | JVM distribution zip from `jvmJar` and `jvmRuntimeClasspath` |
| `triPackageDmg` | macOS | Compressed `.dmg` containing the `.app` bundle |
| `triPackagePkg` | macOS | Component `.pkg` installer for the `.app` bundle |
| `triPackageMsi` | Windows | WiX Toolset v3 `.msi` installer |
| `triPackageDeb` | Linux | Debian `.deb` package |
| `triPackageRpm` | Linux | RPM package |
| `triPackageFlatpak` | Linux | Flatpak bundle |
| `triPackageAppImage` | Linux | AppImage |
| `triPackage` | any | JVM distribution plus installers for the current host |

Packaging uses the host's native toolchain:

- macOS: `hdiutil`, `pkgbuild`
- Windows: WiX Toolset v3 `candle.exe` and `light.exe` on `PATH`
- Linux: `dpkg-deb`, `rpmbuild`, `flatpak-builder`/`flatpak`, and `appimagetool`

Artifacts are written to `build/tri/packages` by default. Set `packaging.outputDirectory` to
change it. Native installer filenames include the target architecture (for example `app-1.0.0-arm64.dmg`).
The icon defaults to the Tri logo bundled in the plugin; `packaging.icon` overrides it. The `icon` file may be `.icns`, `.png`, or `.svg` on macOS; `.ico`, `.png`, or `.svg` on Windows; and `.png` or `.svg` on Linux. For macOS, SVG icons are rasterized, centered on a transparent 1024x1024 canvas with padding, and then converted to ICNS. AppImage converts the default SVG to PNG; custom AppImage icons must be `.png` or `.svg`.

For a JVM-only project, apply Gradle's `application` plugin; `triDistZip` delegates to its
`distZip`. Kotlin Multiplatform projects cannot apply the `application` plugin together with the
Kotlin Multiplatform plugin, so the Tri task builds the equivalent distribution from the JVM
target.

## Plugin packaging

The same `cn.enaium.tri` plugin registers the npm packaging tasks. Configure them through the main
`tri` extension:

```kotlin
tri {
    npm {
        // Required: the public npm package name for your plugin.
        packageName.set("@your-scope/your-tri-plugin")
        description.set("TypeScript client for your Tri plugin")

        // Optional; omit to publish without repository metadata.
        repositoryUrl.set("https://github.com/you/your-tri-plugin.git")

        // Defaults shown for reference.
        readmeFile.set(layout.projectDirectory.file("README.md"))
        // npmDirectory.set(layout.buildDirectory.dir("tri/npm"))
        // kspSchema.set(layout.buildDirectory.file("..."))
        // npmExecutable.set("npm")
    }
}
```

`generatePluginNpm` writes the complete npm package to `build/tri/npm`: `package.json`,
`tsconfig.json`, `src/index.ts`, generated `src/generated.ts`, a temporary `schema.json`, and the
README copied from the plugin module's `README.md`. It provides `generatePluginNpm`, `npmInstall`,
`npmBuild`, `npmPackage`, and `publishNpm`.
`publishNpm` reads `npm.publish.key` from `~/.gradle/gradle.properties` or
`-Pnpm.publish.key=...` and publishes with `npm publish --access public --tag latest`. Official plugin versions and the Gradle plugin version
are independent from the framework version.
