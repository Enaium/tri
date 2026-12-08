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

package cn.enaium.tri.plugin.clipboard

import cn.enaium.tri.TriRuntime
import cn.enaium.tri.rpc.TriRpcException
import com.mobilebytelabs.kmptoolkit.clipboard.testing.FakeClipboard
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ClipboardPluginTest {
    @Test
    fun readsWritesAndReportsText() = runTest {
        val runtime = TriRuntime()
        runtime.plugins.install(ClipboardPlugin(FakeClipboard()))

        assertEquals(
            JsonNull,
            runtime.rpc.dispatch(
                "plugin.clipboard.readText",
                JsonArray(emptyList()),
            ),
        )

        runtime.rpc.dispatch(
            "plugin.clipboard.writeText",
            JsonArray(listOf(JsonPrimitive("hello clipboard"))),
        )

        assertEquals(
            "hello clipboard",
            runtime.rpc.dispatch(
                "plugin.clipboard.readText",
                JsonArray(emptyList()),
            ).jsonPrimitive.content,
        )
        assertEquals(
            "true",
            runtime.rpc.dispatch(
                "plugin.clipboard.hasText",
                JsonArray(emptyList()),
            ).jsonPrimitive.content,
        )
        runtime.close()
    }

    @Test
    fun reportsRefusedWrites() = runTest {
        val runtime = TriRuntime()
        runtime.plugins.install(ClipboardPlugin(FakeClipboard(writable = false)))

        val error = assertFailsWith<TriRpcException> {
            runtime.rpc.dispatch(
                "plugin.clipboard.writeText",
                JsonArray(listOf(JsonPrimitive("blocked"))),
            )
        }
        assertEquals("CLIPBOARD_ERROR", error.code)
        assertEquals(JsonNull, runtime.rpc.dispatch("plugin.clipboard.readText", JsonArray(emptyList())))
        runtime.close()
    }
}
