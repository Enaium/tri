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
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/** Generates a plugin's standalone TypeScript client from its KSP schema. */
@CacheableTask
public abstract class GenerateTriPluginNpmTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val schemaFile: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val packageJson: RegularFileProperty

    @get:Input
    public abstract val projectVersion: Property<String>

    @get:OutputFile
    public abstract val outputFile: RegularFileProperty

    @TaskAction
    public fun generate() {
        val schema = TriSchemaCodec.decode(schemaFile.get().asFile.readText())
        val packageRoot = Json.parseToJsonElement(packageJson.get().asFile.readText()).jsonObject
        val packageName = packageRoot["name"]?.jsonPrimitive?.content
            ?: throw IllegalArgumentException("npm package.json has no name")
        val packageVersion = packageRoot["version"]?.jsonPrimitive?.content
            ?: throw IllegalArgumentException("npm package.json has no version")
        val output = outputFile.get().asFile
        val content = TriPluginTypeScriptGenerator.generate(
            schema = schema,
            packageName = packageName,
            packageVersion = packageVersion,
            projectVersion = projectVersion.get(),
        )
        output.parentFile?.mkdirs()
        output.writeText(content)
        logger.lifecycle("tri: generated ${output.path}")
    }
}
