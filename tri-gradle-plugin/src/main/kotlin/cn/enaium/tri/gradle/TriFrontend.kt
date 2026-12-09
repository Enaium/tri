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

import org.gradle.api.Project
import org.gradle.api.tasks.TaskProvider
import java.io.File

/**
 * Applies frontend defaults and registers the install/build task pipeline.
 *
 * The returned build task is wired to TypeScript generation by [TriPlugin]. Keeping that
 * dependency outside this file lets the frontend pipeline stay independent of the TypeScript
 * task type.
 */
internal fun Project.configureTriFrontend(extension: TriExtension): TaskProvider<TriFrontendBuildTask> {
    val project = this
    val frontend = extension.frontend

    frontend.directory.convention(layout.projectDirectory.dir("src/commonMain/vue"))
    frontend.distDirectory.convention(
        layout.projectDirectory.dir("src/commonMain/resources"),
    )
    frontend.typescriptFile.convention(frontend.directory.file("src/tri/generated.ts"))
    frontend.packageManager.convention("npm")
    frontend.installDependencies.convention(true)

    val windows = System.getProperty("os.name").startsWith("Windows", ignoreCase = true)
    frontend.executable.convention(
        frontend.packageManager.map { manager ->
            resolvePackageManager(manager, windows)
        },
    )
    frontend.installArguments.convention(listOf("install"))
    frontend.buildArguments.convention(listOf("run", "build"))

    val installFrontend = tasks.register(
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

    val buildFrontend = tasks.register(
        "triBuildFrontend",
        TriFrontendBuildTask::class.java,
    ) { task ->
        task.group = "tri"
        task.description = "Builds the frontend into the configured dist directory."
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

    afterEvaluate {
        // Plugin-only projects apply the same plugin but have no frontend directory. Do not
        // wire their ProcessResources tasks to a frontend build in that case.
        if (frontend.directory.get().asFile.resolve("package.json").isFile) {
            plugins.withId("cn.enaium.embedresource") {
                tasks.matching { it.name == "embedResources" }.configureEach { task ->
                    task.dependsOn(buildFrontend)
                }
            }
            tasks.withType(org.gradle.language.jvm.tasks.ProcessResources::class.java)
                .configureEach { task ->
                    task.dependsOn(buildFrontend)
                }
        }
    }
    return buildFrontend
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
