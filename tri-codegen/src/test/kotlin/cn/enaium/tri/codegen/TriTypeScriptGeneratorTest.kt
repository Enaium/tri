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
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TriTypeScriptGeneratorTest {
    private val schema = TriSchema(
        apis = listOf(
            TriApiSchema(
                name = "UserApi",
                client = "user",
                methods = listOf(
                    TriMethodSchema(
                        name = "find",
                        params = listOf(
                            TriParamSchema("id", "string"),
                            TriParamSchema("includePosts", "boolean | null"),
                        ),
                        returnType = "User",
                    ),
                    TriMethodSchema("logout", returnType = "void"),
                ),
            ),
        ),
        types = listOf(
            TriTypeSchema(
                kotlinName = "example.User",
                name = "User",
                kind = "interface",
                properties = listOf(
                    TriPropertySchema("id", "string"),
                    TriPropertySchema("nickname", "string | null"),
                    TriPropertySchema("alias", "string", optional = true),
                ),
            ),
            TriTypeSchema(
                kotlinName = "example.Role",
                name = "Role",
                kind = "enum",
                values = listOf("ADMIN", "USER"),
            ),
            TriTypeSchema(
                kotlinName = "example.Page",
                name = "Page",
                kind = "interface",
                typeParameters = listOf("T"),
                properties = listOf(TriPropertySchema("items", "T[]")),
            ),
            TriTypeSchema(
                kotlinName = "example.Event",
                name = "Event",
                kind = "union",
                discriminator = "kind",
                variants = listOf(
                    TriSealedVariantSchema("Event_Tick", "tick"),
                    TriSealedVariantSchema("Event_Alert", "alert"),
                ),
            ),
            TriTypeSchema(
                kotlinName = "example.Outcome",
                name = "Outcome",
                kind = "union",
                typeParameters = listOf("T"),
                variants = listOf(
                    TriSealedVariantSchema("Outcome_Ok<T>", "ok"),
                ),
            ),
        ),
    )

    @Test
    fun generatesTypedClient() {
        val output = TriTypeScriptGenerator.generate(schema)

        assertContains(output, "export interface User {")
        assertContains(output, "nickname: string | null;")
        assertContains(output, "alias?: string;")
        assertContains(output, """export type Role = "ADMIN" | "USER";""")
        assertContains(output, "export interface Page<T> {")
        assertContains(output, "find(id: string, includePosts: boolean | null): Promise<User>;")
        assertContains(output, "logout(): Promise<void>;")
        assertContains(output, "return runtime().invoke<User>(\"UserApi.find\", [id, includePosts]);")
        assertContains(output, "as UserApi,")
        assertContains(output, "get platform(): TriPlatform")
        assertContains(output, "export type JsonValue =")
        assertContains(output, "export interface TriInsets {")
        assertContains(output, "export interface TriSystem {")
        assertContains(output, "getInsets(): Promise<TriInsets>;")
        assertContains(output, "  system: TriSystem;")
        assertContains(output, "get system(): TriSystem")
        assertContains(output, "export type Event =")
        assertContains(output, """  | ({ kind: "tick" } & (Event_Tick))""")
        assertContains(output, """  | ({ kind: "alert" } & (Event_Alert));""")
        assertContains(output, "export type Outcome<T> =")
        assertContains(output, """  | ({ "type": "ok" } & (Outcome_Ok<T>));""")
    }

    @Test
    fun usesRpcPrefixAndOptionalParameters() {
        val output = TriTypeScriptGenerator.generate(
            TriSchema(
                apis = listOf(
                    TriApiSchema(
                        name = "FsApi",
                        client = "fs",
                        rpcPrefix = "plugin.fs",
                        methods = listOf(
                            TriMethodSchema(
                                name = "info",
                                params = listOf(
                                    TriParamSchema("path", "string"),
                                    TriParamSchema("root", "string | null", optional = true),
                                ),
                                returnType = "FsEntry",
                            ),
                        ),
                    ),
                ),
            ),
        )
        assertContains(output, "info(path: string, root?: string | null): Promise<FsEntry>;")
        assertContains(output, "runtime().invoke<FsEntry>(\"plugin.fs.info\", [path, root]);")
    }

    @Test
    fun escapesInvalidMemberNames() {
        val output = TriTypeScriptGenerator.generate(
            schema.copy(
                apis = listOf(
                    TriApiSchema(
                        name = "WeirdApi",
                        client = "weird",
                        methods = listOf(
                            TriMethodSchema(
                                name = "do-it",
                                params = listOf(TriParamSchema("class", "string")),
                            ),
                        ),
                    ),
                ),
            ),
        )
        assertContains(output, "\"do-it\"(arg0: string): Promise<void>;")
        assertContains(output, "\"do-it\"(arg0: string): Promise<void> {")
    }

    @Test
    fun mergeDeduplicatesAndRejectsConflicts() {
        val merged = TriSchemaCodec.merge(listOf(schema, schema))
        assertEquals(1, merged.apis.size)
        assertEquals(5, merged.types.size)

        val conflicting = schema.copy(apis = listOf(schema.apis.single().copy(client = "other")))
        assertFailsWith<IllegalArgumentException> {
            TriSchemaCodec.merge(listOf(schema, conflicting))
        }
    }

    @Test
    fun rejectsReservedClientName() {
        val invalid = schema.copy(apis = listOf(schema.apis.single().copy(client = "invoke")))
        assertFailsWith<IllegalArgumentException> {
            TriTypeScriptGenerator.generate(invalid)
        }
    }

    @Test
    fun schemaRoundTrips() {
        val encoded = TriSchemaCodec.encode(schema)
        assertEquals(schema, TriSchemaCodec.decode(encoded))
    }
}
