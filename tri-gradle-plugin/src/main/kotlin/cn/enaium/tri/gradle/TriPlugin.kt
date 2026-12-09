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

import org.gradle.api.Plugin
import org.gradle.api.Project
import java.io.File

/**
 * Wires frontend builds, KSP schema aggregation and TypeScript generation into a Gradle project.
 *
 * The plugin never creates a webview. Apply it next to `com.google.devtools.ksp` and
 * `cn.enaium.embedresource`; the `embedResources` task is ordered after `triBuildFrontend`.
 */
public class TriPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val extension = project.extensions.create(
            "tri",
            TriExtension::class.java,
            project.objects,
        )
        val frontend = extension.frontend

        frontend.directory.convention(project.layout.projectDirectory.dir("src/commonMain/vue"))
        frontend.distDirectory.convention(
            project.layout.projectDirectory.dir("src/commonMain/resources"),
        )
        frontend.typescriptFile.convention(frontend.directory.file("src/tri/generated.ts"))
        frontend.packageManager.convention("npm")
        frontend.installDependencies.convention(true)

        val packaging = extension.packaging
        packaging.appName.convention(project.name)
        packaging.appId.convention(project.provider {
            "${project.group}.${project.name}".trim('.')
        })
        packaging.version.convention(project.provider {
            packagingVersion(project.version.toString())
        })
        packaging.vendor.convention("Tri")
        packaging.description.convention(project.name)
        packaging.outputDirectory.convention(project.layout.buildDirectory.dir("tri/packages"))

        val windows = System.getProperty("os.name").startsWith("Windows", ignoreCase = true)
        frontend.executable.convention(
            frontend.packageManager.map { manager ->
                resolvePackageManager(manager, windows)
            },
        )
        frontend.installArguments.convention(
            frontend.packageManager.map { manager ->
                when (manager) {
                    "npm" -> listOf("install")
                    "pnpm" -> listOf("install")
                    "yarn" -> listOf("install")
                    "bun" -> listOf("install")
                    else -> listOf("install")
                }
            },
        )
        frontend.buildArguments.convention(listOf("run", "build"))

        val generateTypeScript = project.tasks.register(
            "generateTriTypeScript",
            GenerateTriTypeScriptTask::class.java,
        ) { task ->
            task.group = "tri"
            task.description = "Merges KSP API schemas and generates the TypeScript client."
            // The KSP dependency is selected in afterEvaluate; the task only reads the schema
            // directory belonging to that target (not every target's output).
            task.outputFile.set(frontend.typescriptFile)
        }

        val installFrontend = project.tasks.register(
            "triInstallFrontend",
            TriFrontendInstallTask::class.java,
        ) { task ->
            task.group = "tri"
            task.description = "Installs frontend dependencies."
            task.executable.set(frontend.executable)
            task.arguments.set(frontend.installArguments)
            task.workingDirectory.set(frontend.directory)
            task.onlyIf { frontend.installDependencies.get() }
            task.inputs.files(frontend.directory.file("package.json"))
            task.inputs.files(
                frontend.directory.file("package-lock.json"),
                frontend.directory.file("pnpm-lock.yaml"),
                frontend.directory.file("yarn.lock"),
                frontend.directory.file("bun.lock"),
                frontend.directory.file("bun.lockb"),
            )
            task.outputs.dir(frontend.directory.dir("node_modules"))
        }

        val buildFrontend = project.tasks.register(
            "triBuildFrontend",
            TriFrontendBuildTask::class.java,
        ) { task ->
            task.group = "tri"
            task.description = "Builds the frontend into the configured dist directory."
            task.dependsOn(generateTypeScript)
            task.dependsOn(installFrontend)
            task.executable.set(frontend.executable)
            task.arguments.set(frontend.buildArguments)
            task.workingDirectory.set(frontend.directory)
            task.outputDirectory.set(frontend.distDirectory)
            task.sources.from(
                frontend.directory.map { directory ->
                    project.fileTree(directory.asFile).matching {
                        it.exclude("node_modules/**")
                        it.exclude("dist/**")
                        it.exclude(".git/**")
                    }
                },
            )
        }

        project.plugins.withId("cn.enaium.embedresource") {
            project.tasks.matching { it.name == "embedResources" }.configureEach { task ->
                task.dependsOn(buildFrontend)
            }
        }

        project.tasks.withType(org.gradle.language.jvm.tasks.ProcessResources::class.java)
            .configureEach { task ->
                task.dependsOn(buildFrontend)
            }

        project.afterEvaluate {
            val apiProjectPath = extension.generateTypesFromProject
            if (apiProjectPath != null) {
                val apiProject = project.project(apiProjectPath)
                val kspTask = kspTaskName(apiProject)
                if (kspTask == null) {
                    project.logger.warn(
                        "tri: no KSP task found in $apiProjectPath. Apply com.google.devtools.ksp " +
                            "and add cn.enaium.tri:tri-ksp to a ksp configuration there.",
                    )
                } else {
                    generateTypeScript.configure { task ->
                        task.dependsOn(apiProject.tasks.named(kspTask))
                        task.schemas.from(schemaFiles(apiProject, kspTask))
                    }
                }
            } else {
                val kspTask = kspTaskName(project)
                when {
                    kspTask == null -> project.logger.info(
                        "tri: no KSP task found; the TypeScript client will be generated without APIs. " +
                            "Apply com.google.devtools.ksp and add tri-ksp to a ksp configuration.",
                    )

                    project.plugins.hasPlugin("cn.enaium.embedresource") -> project.logger.warn(
                        "tri: KSP and cn.enaium.embedresource are applied to the same project. " +
                            "TypeScript generation is skipped to avoid a task cycle; move @TriApi " +
                            "interfaces to a separate module and configure tri { generateTypesFrom(\":api\") }.",
                    )

                    else -> generateTypeScript.configure {
                        it.dependsOn(kspTask)
                        it.schemas.from(schemaFiles(project, kspTask))
                    }
                }
            }
        }

        project.afterEvaluate {
            project.configureTriPackaging(packaging)
        }
    }

    private fun schemaFiles(project: Project, kspTask: String): org.gradle.api.file.FileTree {
        val target = if (kspTask == "kspKotlin") {
            null
        } else {
            kspTask.removePrefix("kspKotlin").replaceFirstChar { it.lowercaseChar() }
        }
        val root = if (target == null) {
            project.layout.buildDirectory.dir("generated/ksp")
        } else {
            project.layout.buildDirectory.dir("generated/ksp/$target")
        }
        return project.fileTree(root.get()).matching {
            it.include("**/META-INF/tri/schema.json")
            it.include("**/tri/schema.json")
        }
    }

    private fun kspTaskName(project: Project): String? {
        val names = project.tasks.names
        return names.firstOrNull { it == "kspKotlinJvm" }
            ?: names.firstOrNull { it == "kspKotlinAndroid" }
            ?: names.firstOrNull { it == "kspKotlin" }
            ?: names.firstOrNull { it == "kspKotlinMacosArm64" }
            ?: names.firstOrNull { it == "kspKotlinIosSimulatorArm64" }
            ?: names.filter {
                it.startsWith("kspKotlin") &&
                    !it.contains("Test") &&
                    !it.contains("Metadata")
            }.firstOrNull()
    }
}

/**
 * Finds the package manager without relying on the PATH inherited by the Gradle daemon.
 * IDEs often launch Gradle with a PATH that omits Homebrew or Node version-manager shims.
 */
private fun resolvePackageManager(manager: String, windows: Boolean): String {
    val names = when (manager) {
        "npm" -> if (windows) listOf("npm.cmd", "npm.exe") else listOf("npm")
        "pnpm" -> if (windows) listOf("pnpm.cmd", "pnpm.exe") else listOf("pnpm")
        "yarn" -> if (windows) listOf("yarn.cmd", "yarn.exe") else listOf("yarn")
        "bun" -> if (windows) listOf("bun.exe", "bun.cmd") else listOf("bun")
        else -> return manager
    }

    val home = System.getProperty("user.home")
    val directories = buildList {
        addAll(System.getenv("PATH").orEmpty().split(File.pathSeparatorChar))
        add("/opt/homebrew/bin")
        add("/usr/local/bin")
        add("$home/.local/bin")
        add("$home/bin")
        if (windows) add("C:\\Program Files\\nodejs")
    }.filter { it.isNotBlank() }

    return directories.asSequence()
        .flatMap { directory -> names.asSequence().map { File(directory, it) } }
        .firstOrNull { it.isFile && it.canExecute() }
        ?.absolutePath
        ?: names.first()
}
