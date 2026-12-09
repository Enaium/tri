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
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Copy
import org.gradle.api.tasks.Exec
import javax.inject.Inject

/**
 * Configuration for the npm side of a Tri plugin package.
 *
 * Defaults match the layout used by official plugins: a `npm` directory next to the Gradle
 * project and the JVM KSP schema under `build/generated/ksp/jvm/jvmMain`.
 */
public abstract class TriPluginNpmExtension @Inject constructor() {
    /** Directory containing the plugin's `package.json`. */
    public abstract val npmDirectory: DirectoryProperty

    /** KSP schema emitted by the plugin's `@TriApi` interface. */
    public abstract val kspSchema: RegularFileProperty

    /** npm executable used by the package tasks. */
    public abstract val npmExecutable: Property<String>
}

/**
 * Adds npm packaging tasks for a Tri plugin in the same target as the application plugin.
 *
 * Plugin projects apply this alongside their KMP/KSP setup, then run [TASK_GENERATE] and
 * [TASK_PACKAGE]. The task implementations live in `tri-gradle-plugin` so every plugin uses the
 * same schema copy and package workflow.
 */
public class TriPluginNpmPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val extension = project.extensions.create(
            "triPluginNpm",
            TriPluginNpmExtension::class.java,
        )
        extension.npmDirectory.convention(project.layout.projectDirectory.dir("npm"))
        extension.kspSchema.convention(
            project.layout.buildDirectory.file(
                "generated/ksp/jvm/jvmMain/resources/META-INF/tri/schema.json",
            ),
        )
        val windows = System.getProperty("os.name").startsWith("Windows", ignoreCase = true)
        extension.npmExecutable.convention(if (windows) "npm.cmd" else "npm")

        val syncSchema = project.tasks.register(TASK_SYNC_SCHEMA, Copy::class.java) { task ->
            task.group = "tri"
            task.description = "Copies the JVM KSP schema into the plugin npm package."
            task.from(extension.kspSchema)
            task.into(extension.npmDirectory)
        }
        project.plugins.withId("com.google.devtools.ksp") {
            syncSchema.configure { it.dependsOn(project.tasks.named("kspKotlinJvm")) }
        }

        project.tasks.register(TASK_GENERATE, GenerateTriPluginNpmTask::class.java) { task ->
            task.group = "tri"
            task.description = "Regenerates the plugin TypeScript client from the KSP schema."
            task.dependsOn(syncSchema)
            task.schemaFile.set(extension.kspSchema)
            task.packageJson.set(extension.npmDirectory.file("package.json"))
            task.projectVersion.set(project.provider { project.version.toString() })
            task.outputFile.set(extension.npmDirectory.file("src/generated.ts"))
        }

        val installNpm = project.tasks.register(TASK_INSTALL, Exec::class.java) { task ->
            task.group = "tri"
            task.description = "Installs the plugin's npm package dependencies."
            task.dependsOn(TASK_SYNC_SCHEMA)
            task.workingDirectory.set(extension.npmDirectory)
            task.doFirst { task.executable = extension.npmExecutable.get() }
            task.args("install", "--no-audit", "--no-fund", "--no-package-lock")
            task.inputs.file(extension.npmDirectory.file("package.json"))
            task.outputs.dir(extension.npmDirectory.dir("node_modules"))
        }

        val buildNpm = project.tasks.register(TASK_BUILD, Exec::class.java) { task ->
            task.group = "tri"
            task.description = "Builds the plugin npm package."
            task.dependsOn(TASK_GENERATE, installNpm)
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

    public companion object {
        /** Task that copies the KSP schema into the npm package. */
        public const val TASK_SYNC_SCHEMA: String = "syncPluginSchema"

        /** Task that regenerates the plugin TypeScript client. */
        public const val TASK_GENERATE: String = "generatePluginNpm"

        /** Task that installs the npm package dependencies. */
        public const val TASK_INSTALL: String = "npmInstall"

        /** Task that builds the npm package. */
        public const val TASK_BUILD: String = "npmBuild"

        /** Task that runs `npm pack`. */
        public const val TASK_PACKAGE: String = "npmPackage"

        /** Task that publishes the npm package to the npm registry. */
        public const val TASK_PUBLISH: String = "publishNpm"
    }
}
