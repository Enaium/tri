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

package cn.enaium.tri.plugin.deeplinking

import cn.enaium.tri.TriRuntime
import cn.enaium.tri.rpc.TriRpcException
import com.mobilebytelabs.kmptoolkit.deeplink.testing.FakeDeepLinkManager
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

class DeepLinkingPluginTest {
    @Test
    fun handlesLinksAndExposesTheLastLink() = runTest {
        val runtime = TriRuntime()
        val manager = FakeDeepLinkManager()
        runtime.plugins.install(DeepLinkingPlugin(manager))

        val link = runtime.rpc.dispatch(
            "plugin.deep-linking.handle",
            JsonArray(listOf(JsonPrimitive("tri-test://product/42?ref=banner"))),
        ).jsonObject

        assertEquals("tri-test", link["scheme"]?.jsonPrimitive?.content)
        assertEquals("product", link["host"]?.jsonPrimitive?.content)
        assertEquals("/42", link["path"]?.jsonPrimitive?.content)
        assertEquals("42", link["pathSegments"]?.jsonArray?.first()?.jsonPrimitive?.content)
        assertEquals("banner", link["queryParams"]?.jsonObject?.get("ref")?.jsonPrimitive?.content)
        assertEquals(listOf("tri-test://product/42?ref=banner"), manager.handled)

        val last = runtime.rpc.dispatch("plugin.deep-linking.lastLink", JsonArray(emptyList()))
        assertEquals(link["raw"], last.jsonObject["raw"])
        runtime.close()
    }

    @Test
    fun clearRemovesTheLastLink() = runTest {
        val runtime = TriRuntime()
        val manager = FakeDeepLinkManager()
        runtime.plugins.install(DeepLinkingPlugin(manager))

        runtime.rpc.dispatch(
            "plugin.deep-linking.handle",
            JsonArray(listOf(JsonPrimitive("tri-test://home"))),
        )
        runtime.rpc.dispatch("plugin.deep-linking.clear", JsonArray(emptyList()))

        assertEquals(JsonNull, runtime.rpc.dispatch("plugin.deep-linking.lastLink", JsonArray(emptyList())))
        assertEquals(1, manager.clearCalls)
        runtime.close()
    }

    @Test
    fun rejectsBlankUris() = runTest {
        val runtime = TriRuntime()
        runtime.plugins.install(DeepLinkingPlugin(FakeDeepLinkManager()))

        val error = assertFailsWith<TriRpcException> {
            runtime.rpc.dispatch(
                "plugin.deep-linking.handle",
                JsonArray(listOf(JsonPrimitive(""))),
            )
        }
        assertEquals("INVALID_ARGUMENTS", error.code)
        runtime.close()
    }
}
