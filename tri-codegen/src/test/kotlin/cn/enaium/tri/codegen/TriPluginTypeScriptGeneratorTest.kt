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

package cn.enaium.tri.codegen

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFailsWith

class TriPluginTypeScriptGeneratorTest {
    private val schema = TriSchema(
        apis = listOf(
            TriApiSchema(
                name = "ClipboardApi",
                client = "clipboard",
                rpcPrefix = "plugin.clipboard",
                methods = listOf(
                    TriMethodSchema(
                        name = "readText",
                        returnType = "string | null",
                    ),
                    TriMethodSchema(
                        name = "writeText",
                        params = listOf(TriParamSchema("text", "string")),
                    ),
                    TriMethodSchema(name = "delete", returnType = "boolean"),
                ),
            ),
        ),
        types = listOf(
            TriTypeSchema(
                kotlinName = "example.FsFileType",
                name = "FsFileType",
                kind = "enum",
                values = listOf("FILE", "IMAGE"),
            ),
            TriTypeSchema(
                kotlinName = "example.FsWriteOptions",
                name = "FsWriteOptions",
                kind = "interface",
                properties = listOf(
                    TriPropertySchema("append", "boolean", optional = true),
                ),
            ),
            TriTypeSchema(
                kotlinName = "example.Outcome",
                name = "Outcome",
                kind = "union",
                discriminator = "kind",
                variants = listOf(TriSealedVariantSchema("Outcome_Ok", "ok")),
            ),
        ),
    )

    @Test
    fun generatesStandalonePluginClient() {
        val output = TriPluginTypeScriptGenerator.generate(
            schema = schema,
            packageName = "@enaium/tri-plugin-clipboard",
            packageVersion = "0.1.0",
            projectVersion = "0.1.0",
        )

        assertContains(output, """export const PLUGIN_ID = "clipboard" as const;""")
        assertContains(output, """export type FsFileType = "FILE" | "IMAGE";""")
        assertContains(output, "append?: boolean;")
        assertContains(output, """  | ({ kind: "ok" } & (Outcome_Ok));""")
        assertContains(output, """return runtime().invoke<string | null>("plugin.clipboard.readText");""")
        assertContains(output, """export function writeText(text: string): Promise<void>""")
        assertContains(output, """export function __tri_delete(): Promise<boolean>""")
        assertContains(output, """export { __tri_delete as delete };""")
    }

    @Test
    fun rejectsMetadataMismatch() {
        assertFailsWith<IllegalArgumentException> {
            TriPluginTypeScriptGenerator.generate(
                schema = schema,
                packageName = "tri-plugin-other",
                packageVersion = "0.1.0",
                projectVersion = "0.1.0",
            )
        }
        assertFailsWith<IllegalArgumentException> {
            TriPluginTypeScriptGenerator.generate(
                schema = schema,
                packageName = "tri-plugin-clipboard",
                packageVersion = "0.1.0",
                projectVersion = "0.2.0",
            )
        }
    }

    @Test
    fun rejectsMultipleApis() {
        assertFailsWith<IllegalArgumentException> {
            TriPluginTypeScriptGenerator.generate(
                schema = schema.copy(apis = schema.apis + schema.apis.single()),
                packageName = "tri-plugin-clipboard",
                packageVersion = "0.1.0",
                projectVersion = "0.1.0",
            )
        }
    }
}
