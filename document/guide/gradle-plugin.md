---
title: Gradle Plugin
description: Frontend builds, TypeScript generation, and plugin packaging tasks.
---

# Gradle Plugin

The `cn.enaium.tri` plugin coordinates frontend builds, TypeScript generation, and resource
embedding.

## Configuration

```kotlin
tri {
    generateTypesFrom(projects.myApp.api)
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

`generateTypesFrom` accepts a type-safe project accessor. The API module must apply KSP and
depend on `cn.enaium.tri:tri-ksp`.

## Tasks

| Task | Purpose |
| --- | --- |
| `triInstallFrontend` | Installs frontend dependencies |
| `generateTriTypeScript` | Merges KSP schemas and writes TypeScript |
| `triBuildFrontend` | Builds the frontend into the configured dist directory |
| `embedResources` | Embeds the built assets through `cn.enaium.embedresource` |

`ProcessResources` and `embedResources` are ordered after the frontend build.

## Plugin packaging

Plugins use the companion plugin shipped by the same artifact:

```kotlin
plugins {
    alias(libs.plugins.tri.plugin)
}
```

It provides `syncPluginSchema`, `generatePluginNpm`, `npmBuild`, `npmPackage`, and `publishNpm`.
`publishNpm` reads `npm.publish.key` from `~/.gradle/gradle.properties` or
`-Pnpm.publish.key=...` and publishes with `npm publish --access public --tag latest`. Plugin
versions are independent from the framework version.
