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

import cn.enaium.tri.codegen.TriPluginTypeScriptGenerator
import cn.enaium.tri.codegen.TriSchemaCodec
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/**
 * Generates the complete npm package for a Tri plugin.
 *
 * The package directory is a build output: `package.json`, `tsconfig.json`, `src/index.ts`,
 * `src/generated.ts`, `schema.json`, and the configured README are all produced here. The public
 * package metadata comes from the `tri { npm { } }` configuration, so external plugin authors
 * can use their own npm scope and repository.
 */
@CacheableTask
public abstract class GenerateTriPluginNpmTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val schemaFile: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val readmeFile: RegularFileProperty

    @get:Input
    public abstract val packageName: Property<String>

    @get:Input
    public abstract val packageDescription: Property<String>

    @get:Input
    @get:Optional
    public abstract val repositoryUrl: Property<String>

    @get:Input
    public abstract val repositoryDirectory: Property<String>

    @get:Input
    public abstract val projectVersion: Property<String>

    @get:OutputDirectory
    public abstract val outputDirectory: DirectoryProperty

    @TaskAction
    public fun generate() {
        val schema = TriSchemaCodec.decode(schemaFile.get().asFile.readText())
        val version = projectVersion.get()
        val output = outputDirectory.get().asFile
        val repositoryBlock = repositoryUrl.orNull
            ?.takeIf { it.isNotBlank() }
            ?.let {
                Template.render(
                    "plugin-npm-repository.json",
                    mapOf(
                        "repositoryUrl" to jsonEscape(it),
                        "repositoryDirectory" to jsonEscape(repositoryDirectory.get()),
                    ),
                )
            }
            .orEmpty()

        output.deleteRecursively()
        output.mkdirs()
        schemaFile.get().asFile.copyTo(output.resolve("schema.json"), overwrite = true)
        readmeFile.get().asFile.copyTo(output.resolve("README.md"), overwrite = true)

        output.resolve("package.json").writeText(
            Template.render(
                "plugin-npm-package.json",
                mapOf(
                    "packageName" to packageName.get(),
                    "version" to version,
                    "description" to jsonEscape(packageDescription.get()),
                    "repositoryBlock" to repositoryBlock,
                ),
            ),
        )
        output.resolve("tsconfig.json").writeText(Template.load("plugin-npm-tsconfig.json"))
        output.resolve("src").mkdirs()
        output.resolve("src/index.ts").writeText(Template.load("plugin-npm-index.ts"))
        output.resolve("src/generated.ts").writeText(
            TriPluginTypeScriptGenerator.generate(
                schema = schema,
                packageName = packageName.get(),
                packageVersion = version,
                projectVersion = version,
            ),
        )
        logger.lifecycle("tri: generated npm package ${output.path}")
    }
}
