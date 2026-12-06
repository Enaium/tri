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

package cn.enaium.tri.plugin.fs

import cn.enaium.tri.TriConfig
import cn.enaium.tri.TriRuntime
import cn.enaium.tri.rpc.TriRpcException
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.cacheDir
import io.github.vinceglb.filekit.delete
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class FileSystemPluginJvmTest {
    @Test
    fun advancedOperationsWorkThroughFileKit() = runTest {
        val runtime = TriRuntime(TriConfig(appId = "cn.enaium.tri.test.fs"))
        try {
            runtime.plugins.install(FileSystemPlugin(area = FileSystemArea.CACHE))

            val roots = call(runtime, "roots").jsonArray
            assertTrue(roots.any { it.jsonObject["id"]?.jsonPrimitive?.content == "files" })
            assertTrue(roots.any { it.jsonObject["id"]?.jsonPrimitive?.content == "cache" })

            call(
                runtime,
                "writeString",
                JsonPrimitive("nested/note.txt"),
                JsonPrimitive("filekit"),
            )

            val info = call(runtime, "info", JsonPrimitive("nested/note.txt")).jsonObject
            assertEquals("note.txt", info["name"]?.jsonPrimitive?.content)
            assertEquals("text/plain", info["mimeType"]?.jsonPrimitive?.content)
            assertNotNull(info["lastModified"])

            val walk = call(runtime, "walk", JsonPrimitive("nested")).jsonArray
            assertEquals(1, walk.size)
            assertEquals("nested/note.txt", walk[0].jsonObject["path"]?.jsonPrimitive?.content)

            val size = call(runtime, "sizeRecursively", JsonPrimitive("nested")).jsonPrimitive.content
            assertEquals("7", size)

            call(
                runtime,
                "copyTo",
                JsonPrimitive("nested/note.txt"),
                JsonPrimitive("copied.txt"),
                kotlinx.serialization.json.JsonNull,
                kotlinx.serialization.json.JsonNull,
                kotlinx.serialization.json.JsonNull,
            )
            assertEquals("filekit", call(runtime, "readString", JsonPrimitive("copied.txt")).jsonPrimitive.content)

            call(
                runtime,
                "atomicMove",
                JsonPrimitive("copied.txt"),
                JsonPrimitive("moved.txt"),
            )
            assertEquals("filekit", call(runtime, "readString", JsonPrimitive("moved.txt")).jsonPrimitive.content)

            call(runtime, "createFile", JsonPrimitive("empty.txt"))
            assertEquals("0", call(runtime, "info", JsonPrimitive("empty.txt")).jsonObject["size"]?.jsonPrimitive?.content)

            call(
                runtime,
                "delete",
                JsonPrimitive("nested"),
                kotlinx.serialization.json.JsonNull,
                JsonPrimitive(true),
            )
            assertEquals("false", call(runtime, "exists", JsonPrimitive("nested")).jsonPrimitive.content)
        } finally {
            runtime.close()
            try {
                FileKit.cacheDir.delete(mustExist = false, recursively = true)
            } catch (_: Throwable) {
                // The test must not mask a failure from the assertions above.
            }
        }
    }

    @Test
    fun optionsControlAppendReadRangesAndCreation() = runTest {
        val runtime = TriRuntime(TriConfig(appId = "cn.enaium.tri.test.fs.options"))
        try {
            runtime.plugins.install(FileSystemPlugin(area = FileSystemArea.CACHE))

            call(runtime, "writeString", JsonPrimitive("options.txt"), JsonPrimitive("hello"))
            call(
                runtime,
                "writeString",
                JsonPrimitive("options.txt"),
                JsonPrimitive(" world"),
                JsonPrimitive(true),
            )
            assertEquals(
                "hello world",
                call(runtime, "readString", JsonPrimitive("options.txt")).jsonPrimitive.content,
            )

            call(runtime, "truncate", JsonPrimitive("options.txt"), JsonPrimitive(5))
            assertEquals(
                "hello",
                call(runtime, "readString", JsonPrimitive("options.txt")).jsonPrimitive.content,
            )

            assertFailsWith<TriRpcException> {
                call(
                    runtime,
                    "writeString",
                    JsonPrimitive("missing.txt"),
                    JsonPrimitive("no"),
                    kotlinx.serialization.json.JsonNull,
                    JsonPrimitive(false),
                )
            }.also { assertEquals("NOT_FOUND", it.code) }

            call(runtime, "createDirectories", JsonPrimitive("parent/child"))
            assertFailsWith<TriRpcException> {
                call(
                    runtime,
                    "createDirectories",
                    JsonPrimitive("parent/child"),
                    JsonPrimitive(true),
                )
            }.also { assertEquals("ALREADY_EXISTS", it.code) }

            call(
                runtime,
                "createFile",
                JsonPrimitive("options.txt"),
                JsonPrimitive(true),
            )
            assertEquals(
                "0",
                call(runtime, "info", JsonPrimitive("options.txt"))
                    .jsonObject["size"]?.jsonPrimitive?.content,
            )

            call(
                runtime,
                "writeBytes",
                JsonPrimitive("bytes.bin"),
                JsonArray(
                    listOf(
                        JsonPrimitive(65),
                        JsonPrimitive(66),
                        JsonPrimitive(0),
                    ),
                ),
            )
            val bytes = call(runtime, "readBytes", JsonPrimitive("bytes.bin")).jsonArray
            assertEquals(listOf("65", "66", "0"), bytes.map { it.jsonPrimitive.content })
        } finally {
            runtime.close()
            try {
                FileKit.cacheDir.delete(mustExist = false, recursively = true)
            } catch (_: Throwable) {
                // The test must not mask a failure from the assertions above.
            }
        }
    }

    private suspend fun call(
        runtime: TriRuntime,
        method: String,
        vararg args: kotlinx.serialization.json.JsonElement,
    ): kotlinx.serialization.json.JsonElement = runtime.rpc.dispatch(
        "plugin.fs.$method",
        JsonArray(args.toList()),
    )
}
