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
import org.gradle.api.tasks.JavaExec
import org.gradle.api.tasks.TaskProvider
import org.gradle.api.tasks.bundling.Zip
import org.gradle.jvm.application.tasks.CreateStartScripts
import java.io.File

private data class NativePackageTarget(
    val suffix: String,
    val os: String,
    val arch: String,
)

private data class PackageTask(
    val format: String,
    val task: TaskProvider<out TriNativePackageTask>,
    val arch: String,
)

private val NATIVE_TARGETS = listOf(
    NativePackageTarget("MacosArm64", "macos", "arm64"),
    NativePackageTarget("MacosX64", "macos", "x64"),
    NativePackageTarget("LinuxX64", "linux", "x64"),
    NativePackageTarget("LinuxArm64", "linux", "arm64"),
    NativePackageTarget("MingwX64", "windows", "x64"),
)

internal fun Project.configureTriPackaging(extension: TriExtension) {
    val packaging = extension.packaging
    packaging.appName.convention(name)
    packaging.appId.convention(provider { "${group}.${name}".trim('.') })
    packaging.version.convention(provider { packagingVersion(version.toString()) })
    packaging.vendor.convention("Tri")
    packaging.description.convention(name)
    packaging.outputDirectory.convention(layout.buildDirectory.dir("tri/packages"))
    afterEvaluate {
        configurePackagingTasks(packaging)
    }
}

private fun Project.configurePackagingTasks(packaging: TriPackagingExtension) {
    var distTask: TaskProvider<out org.gradle.api.Task>? = configureJvmPackaging(packaging)
    val nativeTasks = mutableListOf<PackageTask>()
    val host = hostOs()

    for (target in NATIVE_TARGETS) {
        if (target.os != host) continue
        val linkTaskName = "linkReleaseExecutable${target.suffix}"
        if (!tasks.names.contains(linkTaskName)) continue
        val linkTask = tasks.named(linkTaskName)

        when (target.os) {
            "macos" -> {
                nativeTasks += registerNativePackages(
                    target, linkTask, packaging, "dmg", TriMacPackageTask::class.java,
                ) { format.set("dmg") }
                nativeTasks += registerNativePackages(
                    target, linkTask, packaging, "pkg", TriMacPackageTask::class.java,
                ) { format.set("pkg") }
            }

            "linux" -> {
                nativeTasks += registerNativePackages(
                    target, linkTask, packaging, "deb", TriLinuxPackageTask::class.java,
                ) { format.set("deb") }
                nativeTasks += registerNativePackages(
                    target, linkTask, packaging, "rpm", TriLinuxPackageTask::class.java,
                ) { format.set("rpm") }
                nativeTasks += registerNativePackages(
                    target, linkTask, packaging, "flatpak", TriLinuxPackageTask::class.java,
                ) { format.set("flatpak") }
                nativeTasks += registerNativePackages(
                    target, linkTask, packaging, "appimage", TriLinuxPackageTask::class.java,
                ) { format.set("appimage") }
            }

            "windows" -> {
                nativeTasks += registerNativePackages(
                    target, linkTask, packaging, "msi", TriWindowsPackageTask::class.java,
                ) { }
            }
        }
    }

    val aliases = linkedSetOf<TaskProvider<out org.gradle.api.Task>>()
    val hostArch = hostArch()
    for ((format, tasksForFormat) in nativeTasks.groupBy(PackageTask::format)) {
        val selected = tasksForFormat.firstOrNull { it.arch == hostArch } ?: tasksForFormat.first()
        aliases += alias("triPackage${formatLabel(format)}", selected.task)
    }
    if (aliases.isEmpty() && distTask == null) return

    val aggregate = tasks.register("triPackage") {
        group = "tri"
        description = "Builds the JVM distribution and native installers available on this host."
    }
    aliases.forEach { packageTask -> aggregate.configure { it.dependsOn(packageTask) } }
    distTask?.let { packageTask -> aggregate.configure { it.dependsOn(packageTask) } }
}

private fun Project.configureJvmPackaging(packaging: TriPackagingExtension): TaskProvider<out org.gradle.api.Task>? {
    val jvmJar = tasks.names.firstOrNull { it == "jvmJar" }
    if (jvmJar != null) {
        val main = packaging.mainClass.orElse(provider {
            (tasks.findByName("jvmRun") as? JavaExec)?.mainClass?.orNull
        })
        val runtimeClasspath = configurations.names.firstOrNull { it == "jvmRuntimeClasspath" }
            ?: return null
        val startScripts = tasks.register("triStartScripts", CreateStartScripts::class.java) { task ->
            task.mainClass.set(main)
            task.applicationName = packaging.appName.get()
            task.outputDir = layout.buildDirectory.dir("tri/packaging/jvm/bin").get().asFile
            task.classpath = files(tasks.named(jvmJar), configurations.named(runtimeClasspath))
            task.defaultJvmOpts = buildList {
                add("--enable-native-access=ALL-UNNAMED")
                if (hostOs() == "macos") add("-XstartOnFirstThread")
            }
        }
        return tasks.register("triDistZip", Zip::class.java) { zip ->
            zip.group = "tri"
            zip.description = "Builds a self-contained JVM distribution zip."
            zip.dependsOn(startScripts)
            zip.from(startScripts.map { script -> script.outputDir }) { copy ->
                copy.into("bin")
                copy.filePermissions { permissions -> permissions.unix("rwxr-xr-x") }
            }
            zip.from(tasks.named(jvmJar)) { copy -> copy.into("lib") }
            zip.from(configurations.named(runtimeClasspath)) { copy -> copy.into("lib") }
            zip.archiveFileName.set(provider {
                "${packaging.appName.get()}-${packaging.version.get()}.zip"
            })
            zip.destinationDirectory.set(packaging.outputDirectory.dir("jvm"))
        }
    }

    if (plugins.hasPlugin("application") && tasks.names.contains("distZip")) {
        return alias("triDistZip", tasks.named("distZip"))
    }
    return null
}

private fun <T : TriNativePackageTask> Project.registerNativePackages(
    target: NativePackageTarget,
    linkTask: TaskProvider<out org.gradle.api.Task>,
    packaging: TriPackagingExtension,
    extension: String,
    type: Class<T>,
    configure: T.() -> Unit,
): PackageTask {
    val app = packaging.appName.get()
    val version = packaging.version.get()
    val label = formatLabel(extension)
    val taskName = "triPackage$label${target.suffix}"
    val task = tasks.register(taskName, type) { registered ->
        registered.group = "tri"
        registered.description = "Builds $label for ${target.suffix}."
        registered.appName.set(packaging.appName)
        registered.appId.set(packaging.appId)
        registered.version.set(packaging.version)
        registered.vendor.set(packaging.vendor)
        registered.packageDescription.set(packaging.description)
        registered.icon.set(packaging.icon)
        registered.executable.from(linkTask)
        registered.workDirectory.set(
            layout.buildDirectory.dir(
                "tri/packaging/${target.os}/${target.suffix.lowercase()}/$extension",
            ),
        )
        registered.outputFile.set(
            File(
                packaging.outputDirectory.get().asFile,
                "$app-${packagingVersion(version)}-${target.arch}.$extension",
            ),
        )
        (registered as? TriLinuxPackageTask)?.targetArch?.set(target.arch)
        registered.configure()
    }
    return PackageTask(extension, task, target.arch)
}

private fun formatLabel(format: String): String = when (format) {
    "appimage" -> "AppImage"
    "msi" -> "Msi"
    "dmg" -> "Dmg"
    "pkg" -> "Pkg"
    "deb" -> "Deb"
    "rpm" -> "Rpm"
    "flatpak" -> "Flatpak"
    else -> format.replaceFirstChar(Char::uppercaseChar)
}

private fun Project.alias(
    name: String,
    dependency: TaskProvider<out org.gradle.api.Task>,
): TaskProvider<out org.gradle.api.Task> {
    val existing = tasks.names.find { it == name }
    if (existing != null) return tasks.named(existing)
    return tasks.register(name) { task ->
        task.group = "tri"
        task.description = "Builds $name."
        task.dependsOn(dependency)
    }
}
