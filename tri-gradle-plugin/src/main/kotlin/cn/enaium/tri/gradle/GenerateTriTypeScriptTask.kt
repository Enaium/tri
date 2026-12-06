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

import cn.enaium.tri.codegen.TriSchemaCodec
import cn.enaium.tri.codegen.TriTypeScriptGenerator
import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/** Merges KSP schemas from every target and writes one TypeScript client. */
public abstract class GenerateTriTypeScriptTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val schemas: ConfigurableFileCollection

    @get:OutputFile
    public abstract val outputFile: RegularFileProperty

    @TaskAction
    public fun generate() {
        val files = schemas.files.filter { it.isFile }.sortedBy { it.path }
        if (files.isEmpty()) {
            logger.warn(
                "tri: no KSP schemas found. Apply com.google.devtools.ksp and add " +
                    "cn.enaium.tri:tri-ksp to the kspJvm (or kspAndroid) configuration.",
            )
        }

        val schema = TriSchemaCodec.merge(files.map { TriSchemaCodec.decode(it.readText()) })
        val output = outputFile.get().asFile
        output.parentFile?.mkdirs()
        output.writeText(TriTypeScriptGenerator.generate(schema))
        logger.lifecycle(
            "tri: generated ${output.path} with ${schema.apis.size} API(s) and " +
                "${schema.types.size} type(s)",
        )
    }
}
