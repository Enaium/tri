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
import org.gradle.api.file.FileTree
import org.gradle.api.tasks.TaskProvider

/**
 * Registers the TypeScript generation task and resolves which KSP output feeds it.
 *
 * The task is returned so [TriPlugin] can add it to the frontend build graph without this file
 * knowing about frontend task types.
 */
internal fun Project.configureTriTypeScript(extension: TriExtension): TaskProvider<GenerateTriTypeScriptTask> {
    val project = this
    val generateTypeScript = tasks.register(
        "generateTriTypeScript",
        GenerateTriTypeScriptTask::class.java,
    ) { task ->
        task.group = "tri"
        task.description = "Merges KSP API schemas and generates the TypeScript client."
        // The KSP dependency is selected in afterEvaluate; the task only reads the schema
        // directory belonging to that target (not every target's output).
        task.outputFile.set(extension.frontend.typescriptFile)
    }

    afterEvaluate {
        val apiProjectPath = extension.generateTypesFromProject
        if (apiProjectPath != null) {
            val apiProject = project.project(apiProjectPath)
            val kspTask = apiProject.kspTaskName()
            if (kspTask == null) {
                project.logger.warn(
                    "tri: no KSP task found in $apiProjectPath. Apply com.google.devtools.ksp " +
                        "and add cn.enaium.tri:tri-ksp to a ksp configuration there.",
                )
            } else {
                generateTypeScript.configure { task ->
                    task.dependsOn(apiProject.tasks.named(kspTask))
                    task.schemas.from(apiProject.schemaFiles(kspTask))
                }
            }
        } else {
            val kspTask = project.kspTaskName()
            when {
                kspTask == null -> project.logger.info(
                    "tri: no KSP task found; the TypeScript client will be generated without APIs. " +
                        "Apply com.google.devtools.ksp and add tri-ksp to a ksp configuration.",
                )

                project.plugins.hasPlugin("cn.enaium.embedresource") -> project.logger.warn(
                    "tri: KSP and cn.enaium.embedresource are applied to the same project. " +
                        "TypeScript generation is skipped to avoid a task cycle; move @TriApi " +
                        "interfaces to a separate module and configure " +
                        "tri { generateTypesFrom(\":api\") }.",
                )

                else -> generateTypeScript.configure { task ->
                    task.dependsOn(kspTask)
                    task.schemas.from(project.schemaFiles(kspTask))
                }
            }
        }
    }
    return generateTypeScript
}

private fun Project.schemaFiles(kspTask: String): FileTree {
    val target = if (kspTask == "kspKotlin") {
        null
    } else {
        kspTask.removePrefix("kspKotlin").replaceFirstChar { it.lowercaseChar() }
    }
    val root = if (target == null) {
        layout.buildDirectory.dir("generated/ksp")
    } else {
        layout.buildDirectory.dir("generated/ksp/$target")
    }
    return fileTree(root.get()).matching {
        it.include("**/META-INF/tri/schema.json")
        it.include("**/tri/schema.json")
    }
}

private fun Project.kspTaskName(): String? {
    val names = tasks.names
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
