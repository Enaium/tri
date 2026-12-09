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

/**
 * Entry point for the Tri Gradle plugin.
 *
 * Each configuration concern is implemented as a `Project` extension function in its own file:
 * [configureTriFrontend], [configureTriTypeScript], [configureTriPackaging], and
 * [configureTriNpm].
 * This class only creates the single `tri` extension and wires the generated task graph.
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

        val buildFrontend = project.configureTriFrontend(extension)
        val generateTypeScript = project.configureTriTypeScript(extension)
        // The frontend build consumes the generated client, but TypeScript generation needs the
        // frontend defaults for its output path. Wire them after both tasks are registered.
        buildFrontend.configure { task ->
            task.dependsOn(generateTypeScript)
        }

        project.configureTriPackaging(extension)
        project.configureTriNpm(extension.npm)
    }
}
