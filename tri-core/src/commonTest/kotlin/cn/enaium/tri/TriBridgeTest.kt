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

import cn.enaium.tri.rpc.TriRpcException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TriBridgeTest {
    private val fake = FakeWebView()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val runtime = TriRuntime(scope = scope)
    private val json = Json

    @Test
    fun invokeReturnsResultAndPayloadIsDelivered() = runBlocking {
        runtime.rpc.register("math.add") { args ->
            val values = args.jsonArray
            JsonPrimitive(
                values[0].jsonPrimitive.content.toInt() + values[1].jsonPrimitive.content.toInt(),
            )
        }

        runtime.start(fake)
        assertTrue(fake.bootstrap.contains("window.__tri"))
        assertEquals("tri://localhost/index.html", fake.loadedUrl)

        fake.receive("""{"v":1,"type":"ready"}""")
        withTimeout(5_000) { runtime.ready.first { it } }

        fake.receive("""{"v":1,"type":"invoke","id":"a1","method":"math.add","args":[2,3]}""")
        val response = nextMessage()
        assertEquals("result", response["type"]?.jsonPrimitive?.content)
        assertEquals("a1", response["id"]?.jsonPrimitive?.content)
        assertEquals(5, response["result"]?.jsonPrimitive?.content?.toInt())

        runtime.close()
    }

    @Test
    fun errorIsStructured() = runBlocking {
        runtime.rpc.register("fail") {
            throw TriRpcException("NOPE", "failed on purpose")
        }

        runtime.start(fake)
        fake.receive("""{"v":1,"type":"ready"}""")
        withTimeout(5_000) { runtime.ready.first { it } }

        fake.receive("""{"v":1,"type":"invoke","id":"e1","method":"fail","args":[]}""")
        val response = nextMessage()
        assertEquals("error", response["type"]?.jsonPrimitive?.content)
        val error = response["error"]?.jsonObject
        assertEquals("NOPE", error?.get("code")?.jsonPrimitive?.content)
        assertEquals("failed on purpose", error?.get("message")?.jsonPrimitive?.content)

        runtime.close()
    }

    @Test
    fun unknownMethodIsReported() = runBlocking {
        runtime.start(fake)
        fake.receive("""{"v":1,"type":"ready"}""")
        withTimeout(5_000) { runtime.ready.first { it } }

        fake.receive("""{"v":1,"type":"invoke","id":"u1","method":"missing","args":[]}""")
        val response = nextMessage()
        assertEquals("METHOD_NOT_FOUND", response["error"]?.jsonObject?.get("code")?.jsonPrimitive?.content)

        runtime.close()
    }

    @Test
    fun kotlinEventIsPushedToPage() = runBlocking {
        runtime.start(fake)
        fake.receive("""{"v":1,"type":"ready"}""")
        withTimeout(5_000) { runtime.ready.first { it } }

        runtime.events.emit("tick", JsonPrimitive(7))
        val response = nextMessage()
        assertEquals("event", response["type"]?.jsonPrimitive?.content)
        assertEquals("tick", response["event"]?.jsonPrimitive?.content)
        assertEquals(7, response["payload"]?.jsonPrimitive?.content?.toInt())

        runtime.close()
    }

    @Test
    fun eventsAreQueuedBeforeReady() = runBlocking {
        runtime.start(fake)
        runtime.events.emit("early", JsonPrimitive("queued"))
        fake.receive("""{"v":1,"type":"ready"}""")
        withTimeout(5_000) { runtime.ready.first { it } }

        val response = nextMessage()
        assertEquals("early", response["event"]?.jsonPrimitive?.content)
        assertEquals("queued", response["payload"]?.jsonPrimitive?.content)

        runtime.close()
    }

    @Test
    fun systemInsetsAreExposedToJavaScript() = runBlocking {
        runtime.insets = TriInsets(top = 24.0, right = 3.0, bottom = 48.0, left = 4.0)
        runtime.start(fake)
        fake.receive("""{"v":1,"type":"ready"}""")
        withTimeout(5_000) { runtime.ready.first { it } }

        val insetsEvent = nextMessage()
        assertEquals("event", insetsEvent["type"]?.jsonPrimitive?.content)
        assertEquals(TriRuntime.INSETS_EVENT, insetsEvent["event"]?.jsonPrimitive?.content)
        val eventPayload = insetsEvent["payload"]?.jsonObject
        assertEquals(24.0, eventPayload?.get("top")?.jsonPrimitive?.content?.toDouble())

        fake.receive(
            """{"v":1,"type":"invoke","id":"i1","method":"system.getInsets","args":[]}""",
        )
        val response = nextMessage()
        assertEquals("result", response["type"]?.jsonPrimitive?.content)
        assertEquals("i1", response["id"]?.jsonPrimitive?.content)
        val result = response["result"]?.jsonObject
        assertEquals(24.0, result?.get("top")?.jsonPrimitive?.content?.toDouble())
        assertEquals(3.0, result?.get("right")?.jsonPrimitive?.content?.toDouble())
        assertEquals(48.0, result?.get("bottom")?.jsonPrimitive?.content?.toDouble())
        assertEquals(4.0, result?.get("left")?.jsonPrimitive?.content?.toDouble())

        runtime.close()
    }

    @Test
    fun javascriptEventReachesKotlinListener() = runBlocking {
        runtime.start(fake)
        fake.receive("""{"v":1,"type":"ready"}""")
        withTimeout(5_000) { runtime.ready.first { it } }

        val received = Channel<JsonPrimitive>(1)
        val subscription = runtime.events.on("from-js") { payload ->
            received.trySend(payload as JsonPrimitive)
        }

        fake.receive("""{"v":1,"type":"emit","event":"from-js","payload":"hello"}""")
        val payload = withTimeout(5_000) { received.receive() }
        assertEquals("hello", payload.content)

        subscription.cancel()
        runtime.close()
    }

    private suspend fun nextMessage(): JsonObject {
        val script = withTimeout(5_000) { fake.evaluated.receive() }
        val prefix = "window.__tri && window.__tri.__receive("
        assertTrue(script.startsWith(prefix), script)
        val literal = script.removePrefix(prefix).removeSuffix(");")
        return json.parseToJsonElement(literal).jsonPrimitive.content
            .let { json.parseToJsonElement(it).jsonObject }
    }
}

private class FakeWebView : TriWebView {
    val evaluated = Channel<String>(Channel.UNLIMITED)
    lateinit var bootstrap: String
    var loadedUrl: String? = null
    private var handler: ((String) -> Unit)? = null

    override fun installBootstrap(script: String) {
        bootstrap = script
    }

    override fun setMessageHandler(handler: (String) -> Unit) {
        this.handler = handler
    }

    override fun evaluate(script: String) {
        evaluated.trySend(script)
    }

    override fun load(url: String) {
        loadedUrl = url
    }

    override fun entryUrl(config: TriConfig): String = config.entryUrl()

    override fun close() {
        handler = null
    }

    fun receive(message: String) {
        handler?.invoke(message)
    }
}
