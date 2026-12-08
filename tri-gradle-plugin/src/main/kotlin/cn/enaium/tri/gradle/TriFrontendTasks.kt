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

import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import java.io.File
import javax.inject.Inject

/** Runs a frontend package-manager command. */
public abstract class TriFrontendExecTask : DefaultTask() {
    @get:Input
    public abstract val executable: Property<String>

    @get:Input
    public abstract val arguments: ListProperty<String>

    @get:Internal
    public abstract val workingDirectory: DirectoryProperty

    @get:Inject
    public abstract val execOperations: ExecOperations

    @TaskAction
    public fun run() {
        val directory = workingDirectory.get().asFile
        check(directory.isDirectory) { "tri: frontend directory does not exist: $directory" }
        val command = executable.get()
        execOperations.exec { spec ->
            spec.workingDir(directory)
            // npm and friends are often scripts with `#!/usr/bin/env node`; keep their install
            // directory on PATH so the shebang can find node even when the Gradle daemon cannot.
            val commandFile = File(command)
            if (commandFile.isAbsolute) {
                val directories = linkedSetOf(commandFile.parentFile.absolutePath)
                commandFile.canonicalFile.parentFile?.let { directories.add(it.absolutePath) }
                System.getenv("PATH")?.takeIf { it.isNotEmpty() }?.let { directories.add(it) }
                spec.environment("PATH", directories.joinToString(File.pathSeparator))
            }
            spec.commandLine(command, *arguments.get().toTypedArray())
        }
    }
}

/** Frontend install step. Always runs; package managers are cheap when up to date. */
public abstract class TriFrontendInstallTask : TriFrontendExecTask()

/** Frontend build step with declared inputs and outputs. */
public abstract class TriFrontendBuildTask : TriFrontendExecTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val sources: ConfigurableFileCollection

    @get:OutputDirectory
    public abstract val outputDirectory: DirectoryProperty

}
