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

package cn.enaium.tri

import cn.enaium.tri.plugin.TriPlugin
import cn.enaium.tri.plugin.TriPluginContext
import cn.enaium.tri.rpc.TriRpcException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TriPluginTest {
    @Test
    fun pluginRegistersNamespacedRpcAndRemovesItOnDispose() = runTest {
        val runtime = TriRuntime()
        val plugin = object : TriPlugin {
            override val id: String = "demo"

            override fun install(context: TriPluginContext) {
                context.rpc("ping") { JsonPrimitive("pong") }
            }
        }

        val handle = runtime.plugins.install(plugin)
        assertTrue(runtime.plugins.isInstalled("demo"))
        assertEquals(
            JsonPrimitive("pong"),
            runtime.rpc.dispatch("plugin.demo.ping", JsonNull),
        )

        handle.close()
        assertFalse(runtime.plugins.isInstalled("demo"))
        assertFailsWith<TriRpcException> {
            runtime.rpc.dispatch("plugin.demo.ping", JsonNull)
        }
        runtime.close()
    }

    @Test
    fun duplicatePluginIdIsRejected() = runTest {
        val runtime = TriRuntime()
        val plugin = object : TriPlugin {
            override val id: String = "demo"
            override fun install(context: TriPluginContext) = Unit
        }

        runtime.plugins.install(plugin)
        assertFailsWith<IllegalStateException> { runtime.plugins.install(plugin) }
        runtime.close()
    }

    @Test
    fun failedInstallationRollsBackRegistrations() = runTest {
        val runtime = TriRuntime()
        val plugin = object : TriPlugin {
            override val id: String = "broken"

            override fun install(context: TriPluginContext) {
                context.rpc("method") { JsonPrimitive("unreachable") }
                error("installation failed")
            }
        }

        assertFailsWith<IllegalStateException> { runtime.plugins.install(plugin) }
        assertFalse(runtime.plugins.isInstalled("broken"))
        assertFailsWith<TriRpcException> {
            runtime.rpc.dispatch("plugin.broken.method", JsonNull)
        }
        runtime.close()
    }

    @Test
    fun runtimeCloseDisposesInstalledPlugins() {
        val runtime = TriRuntime()
        runtime.plugins.install(
            object : TriPlugin {
                override val id: String = "demo"
                override fun install(context: TriPluginContext) {
                    context.rpc("ping") { JsonPrimitive("pong") }
                }
            },
        )

        runtime.close()
        assertTrue(runtime.plugins.installedPlugins.isEmpty())
    }
}
