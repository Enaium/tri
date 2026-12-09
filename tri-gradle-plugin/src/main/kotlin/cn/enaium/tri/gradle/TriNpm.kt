/*
 * Copyright (c) 2026 Enaium
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package cn.enaium.tri.gradle

import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.tasks.Exec

/**
 * Registers the npm client packaging tasks on the project using the main `tri` extension.
 *
 * This is intentionally not a separate Gradle plugin: Tri exposes one plugin ID and one
 * extension, with npm packaging available through `tri { npm { ... } }`.
 */

private const val TASK_GENERATE: String = "generatePluginNpm"
private const val TASK_INSTALL: String = "npmInstall"
private const val TASK_BUILD: String = "npmBuild"
private const val TASK_PACKAGE: String = "npmPackage"
private const val TASK_PUBLISH: String = "publishNpm"

internal fun Project.configureTriNpm(extension: TriNpmExtension) {
    val project = this
    extension.npmDirectory.convention(project.layout.buildDirectory.dir("tri/npm"))
    extension.kspSchema.convention(
        project.layout.buildDirectory.file(
            "generated/ksp/jvm/jvmMain/resources/META-INF/tri/schema.json",
        ),
    )
    extension.readmeFile.convention(project.layout.projectDirectory.file("README.md"))
    extension.description.convention(
        project.provider {
            project.description?.takeIf { it.isNotBlank() }
                ?: "TypeScript client for the Tri ${project.name} plugin"
        },
    )
    extension.repositoryDirectory.convention(
        project.provider { project.path.removePrefix(":").replace(':', '/') },
    )
    val windows = System.getProperty("os.name").startsWith("Windows", ignoreCase = true)
    extension.npmExecutable.convention(if (windows) "npm.cmd" else "npm")

    val generateNpm = project.tasks.register(TASK_GENERATE, GenerateTriPluginNpmTask::class.java) { task ->
        task.group = "tri"
        task.description = "Generates the plugin npm package from the KSP schema and module README."
        task.schemaFile.set(extension.kspSchema)
        task.readmeFile.set(extension.readmeFile)
        task.projectVersion.set(project.provider { project.version.toString() })
        task.packageName.set(extension.packageName)
        task.packageDescription.set(extension.description)
        task.repositoryUrl.set(extension.repositoryUrl)
        task.repositoryDirectory.set(extension.repositoryDirectory)
        task.outputDirectory.set(extension.npmDirectory)
    }
    project.plugins.withId("com.google.devtools.ksp") {
        generateNpm.configure { it.dependsOn(project.tasks.named("kspKotlinJvm")) }
    }

    val installNpm = project.tasks.register(TASK_INSTALL, Exec::class.java) { task ->
        task.group = "tri"
        task.description = "Installs the plugin's npm package dependencies."
        task.dependsOn(generateNpm)
        task.workingDirectory.set(extension.npmDirectory)
        task.doFirst { task.executable = extension.npmExecutable.get() }
        task.args("install", "--no-audit", "--no-fund", "--no-package-lock")
        task.inputs.file(extension.npmDirectory.file("package.json"))
        task.outputs.dir(extension.npmDirectory.dir("node_modules"))
    }

    val buildNpm = project.tasks.register(TASK_BUILD, Exec::class.java) { task ->
        task.group = "tri"
        task.description = "Builds the plugin npm package."
        task.dependsOn(generateNpm, installNpm)
        task.doFirst { task.executable = extension.npmExecutable.get() }
        task.args("run", "build")
        task.workingDirectory.set(extension.npmDirectory)
    }

    project.tasks.register(TASK_PACKAGE, Exec::class.java) { task ->
        task.group = "tri"
        task.description = "Packs the plugin npm package after building it."
        task.dependsOn(buildNpm)
        task.doFirst { task.executable = extension.npmExecutable.get() }
        task.args("pack")
        task.workingDirectory.set(extension.npmDirectory)
    }

    val npmPublishKey = project.providers.gradleProperty("npm.publish.key")
    project.tasks.register(TASK_PUBLISH, Exec::class.java) { task ->
        task.group = "publishing"
        task.description = "Publishes the plugin npm package to the npm registry."
        task.dependsOn(buildNpm)
        task.workingDirectory.set(extension.npmDirectory)
        task.doFirst {
            val key = npmPublishKey.orNull?.takeIf { it.isNotBlank() }
                ?: throw GradleException(
                    "npm.publish.key is not set: add it to ~/.gradle/gradle.properties " +
                        "or pass -Pnpm.publish.key=<token>",
                )
            // npm expands NODE_AUTH_TOKEN from the environment; keep the token
            // out of package.json, the tarball, and Gradle's command line.
            extension.npmDirectory.get().asFile.resolve(".npmrc").writeText(
                "//registry.npmjs.org/:_authToken=\${NODE_AUTH_TOKEN}\n",
            )
            task.environment("NODE_AUTH_TOKEN", key)
            task.executable = extension.npmExecutable.get()
        }
        task.args("publish", "--access", "public", "--tag", "latest")
    }
}
