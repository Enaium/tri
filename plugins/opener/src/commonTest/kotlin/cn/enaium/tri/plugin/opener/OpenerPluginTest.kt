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

package cn.enaium.tri.plugin.opener

import cn.enaium.tri.TriRuntime
import cn.enaium.tri.rpc.TriRpcException
import com.mobilebytelabs.kmptoolkit.openurl.AppHint
import com.mobilebytelabs.kmptoolkit.openurl.testing.FakeUrlLauncher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class OpenerPluginTest {
    @Test
    fun opensUrlsThroughTheInjectedLauncher() = runTest {
        val runtime = TriRuntime()
        val launcher = FakeUrlLauncher()
        runtime.plugins.install(OpenerPlugin(launcher))

        val opened = runtime.rpc.dispatch(
            "plugin.opener.openUrl",
            JsonArray(listOf(JsonPrimitive("https://example.com"))),
        ).jsonPrimitive.content
        assertEquals("true", opened)
        assertEquals("https://example.com", launcher.opened.single().url)

        val browser = runtime.rpc.dispatch(
            "plugin.opener.openInBrowser",
            JsonArray(listOf(JsonPrimitive("https://example.com"))),
        ).jsonPrimitive.content
        assertEquals("true", browser)
        assertTrue(launcher.opened.last().browser)

        val inApp = runtime.rpc.dispatch(
            "plugin.opener.openInApp",
            JsonArray(listOf(JsonPrimitive("https://example.com"))),
        ).jsonPrimitive.content
        assertEquals("true", inApp)
        assertEquals("https://example.com", launcher.openedInApp.single())
        runtime.close()
    }

    @Test
    fun passesHintsToOpenWithApp() = runTest {
        val runtime = TriRuntime()
        val launcher = FakeUrlLauncher()
        runtime.plugins.install(OpenerPlugin(launcher))

        val result = runtime.rpc.dispatch(
            "plugin.opener.openWithApp",
            JsonArray(
                listOf(
                    JsonPrimitive("mailto:hello@example.com"),
                    JsonPrimitive("EMAIL"),
                ),
            ),
        ).jsonObject
        assertEquals("SUCCESS", result["status"]?.jsonPrimitive?.content)
        assertEquals(AppHint.EMAIL, launcher.opened.single().appHint)

        val custom = runtime.rpc.dispatch(
            "plugin.opener.openWithApp",
            JsonArray(
                listOf(
                    JsonPrimitive("https://example.com"),
                    JsonPrimitive("CUSTOM"),
                    JsonPrimitive("com.example.app"),
                ),
            ),
        ).jsonObject
        assertEquals("SUCCESS", custom["status"]?.jsonPrimitive?.content)
        assertEquals(AppHint.Custom("com.example.app"), launcher.opened.last().appHint)
        runtime.close()
    }

    @Test
    fun canOpenUsesTheLauncherPredicate() = runTest {
        val runtime = TriRuntime()
        val launcher = FakeUrlLauncher(canOpenPredicate = { false })
        runtime.plugins.install(OpenerPlugin(launcher))

        val result = runtime.rpc.dispatch(
            "plugin.opener.canOpen",
            JsonArray(listOf(JsonPrimitive("https://example.com"))),
        )
        assertEquals("false", result.jsonPrimitive.content)
        runtime.close()
    }

    @Test
    fun rejectsInvalidArguments() = runTest {
        val runtime = TriRuntime()
        runtime.plugins.install(OpenerPlugin(FakeUrlLauncher()))

        val blank = assertFailsWith<TriRpcException> {
            runtime.rpc.dispatch(
                "plugin.opener.openUrl",
                JsonArray(listOf(JsonPrimitive(" "))),
            )
        }
        assertEquals("INVALID_ARGUMENTS", blank.code)

        val customWithoutPackage = assertFailsWith<TriRpcException> {
            runtime.rpc.dispatch(
                "plugin.opener.openWithApp",
                JsonArray(
                    listOf(
                        JsonPrimitive("https://example.com"),
                        JsonPrimitive("CUSTOM"),
                        JsonNull,
                    ),
                ),
            )
        }
        assertEquals("INVALID_ARGUMENTS", customWithoutPackage.code)
        runtime.close()
    }
}
