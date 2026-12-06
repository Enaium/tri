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

import cn.enaium.tri.TriRuntime
import cn.enaium.tri.rpc.TriRpcException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FileSystemPluginTest {
    private val gateway = FakeGateway()
    private val runtime = TriRuntime()

    @Test
    fun methodsAreNamespacedAndOperateOnTheGateway() = runTest {
        runtime.plugins.install(FileSystemPlugin(gateway))

        val write = runtime.rpc.dispatch(
            "plugin.fs.writeString",
            JsonArray(listOf(JsonPrimitive("notes/hello.txt"), JsonPrimitive("hello"))),
        )
        assertEquals(JsonNull, write)

        val read = runtime.rpc.dispatch(
            "plugin.fs.readString",
            JsonArray(listOf(JsonPrimitive("notes/hello.txt"))),
        )
        assertEquals("hello", read.jsonPrimitive.content)

        val list = runtime.rpc.dispatch(
            "plugin.fs.list",
            JsonArray(listOf(JsonPrimitive("notes"))),
        ).jsonArray
        assertEquals(1, list.size)
        assertEquals("notes/hello.txt", list[0].jsonObject["path"]?.jsonPrimitive?.content)
    }

    @Test
    fun uninstallRemovesGeneratedAdapterMethods() = runTest {
        val handle = runtime.plugins.install(FileSystemPlugin(gateway))
        handle.close()

        assertFailsWith<TriRpcException> {
            runtime.rpc.dispatch(
                "plugin.fs.readString",
                JsonArray(listOf(JsonPrimitive("notes/hello.txt"))),
            )
        }.also { assertEquals("METHOD_NOT_FOUND", it.code) }
    }

    @Test
    fun pickerValidatesInitialPath() = runTest {
        runtime.plugins.install(FileSystemPlugin(gateway))

        assertFailsWith<TriRpcException> {
            runtime.rpc.dispatch(
                "plugin.fs.openDirectoryPicker",
                JsonArray(listOf(JsonPrimitive("../secret"))),
            )
        }.also { assertEquals("INVALID_PATH", it.code) }
    }

    @Test
    fun filePickerValidatesInitialPathAfterDecodingEnums() = runTest {
        runtime.plugins.install(FileSystemPlugin(gateway))

        assertFailsWith<TriRpcException> {
            runtime.rpc.dispatch(
                "plugin.fs.openFilePicker",
                JsonArray(
                    listOf(
                        JsonPrimitive("FILE"),
                        JsonNull,
                        JsonNull,
                        JsonNull,
                        JsonPrimitive("../secret"),
                    ),
                ),
            )
        }.also { assertEquals("INVALID_PATH", it.code) }
    }

    @Test
    fun traversalIsRejected() = runTest {
        runtime.plugins.install(FileSystemPlugin(gateway))

        assertFailsWith<TriRpcException> {
            runtime.rpc.dispatch(
                "plugin.fs.readString",
                JsonArray(listOf(JsonPrimitive("../secret"))),
            )
        }.also { assertEquals("INVALID_PATH", it.code) }
    }

    @Test
    fun readOnlyRejectsWrites() = runTest {
        runtime.plugins.install(FileSystemPlugin(gateway, readOnly = true))

        assertFailsWith<TriRpcException> {
            runtime.rpc.dispatch(
                "plugin.fs.writeString",
                JsonArray(listOf(JsonPrimitive("notes.txt"), JsonPrimitive("no"))),
            )
        }.also { assertEquals("READ_ONLY", it.code) }
    }

    private class FakeGateway : FileSystemGateway {
        private val files = mutableMapOf<String, ByteArray>()

        override suspend fun info(path: String): FsEntry {
            val bytes = files[path] ?: throw TriRpcException("NOT_FOUND", "missing")
            return FsEntry(path, path.substringAfterLast('/'), false, bytes.size.toLong(), null, null, null)
        }

        override suspend fun exists(path: String): Boolean = path in files

        override suspend fun list(path: String): List<FsEntry> =
            files.keys.filter { it.startsWith("$path/") }.map { info(it) }

        override suspend fun walk(path: String, maxDepth: Int): List<FsEntry> =
            files.keys.filter { it.startsWith("$path/") }.map { info(it) }

        override suspend fun sizeRecursively(path: String): Long =
            files.keys.filter { it.startsWith("$path/") }.sumOf { files.getValue(it).size.toLong() }

        override suspend fun readText(path: String): String =
            files[path]?.decodeToString() ?: throw TriRpcException("NOT_FOUND", "missing")

        override suspend fun writeText(path: String, contents: String) {
            files[path] = contents.encodeToByteArray()
        }

        override suspend fun readBytes(path: String): ByteArray = files[path] ?: ByteArray(0)
        override suspend fun writeBytes(path: String, bytes: ByteArray) { files[path] = bytes }
        override suspend fun createDirectory(path: String) = Unit
        override suspend fun delete(path: String, recursive: Boolean): Boolean = files.remove(path) != null
    }
}
