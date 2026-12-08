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

import cn.enaium.tri.event.TriEventBus
import cn.enaium.tri.rpc.TriRpcException
import cn.enaium.tri.rpc.TriRpcRegistry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * Implements the Tri wire protocol on top of a [TriWebView].
 *
 * Wire format (version 1):
 * - JS -> Kotlin: `{v,type:"invoke",id,method,args}` and `{v,type:"emit",event,payload}`
 * - Kotlin -> JS: `{v,type:"result",id,result}`, `{v,type:"error",id,error}` and
 *   `{v,type:"event",event,payload}`
 *
 * `system.getInsets` is handled by the bridge itself so applications and plugins do not need to
 * register the built-in system API.
 */
internal class TriBridge(
    val webView: TriWebView,
    private val rpc: TriRpcRegistry,
    private val events: TriEventBus,
    private val config: TriConfig,
    private val json: Json,
    private val scope: CoroutineScope,
    private val insets: () -> TriInsets,
    private val ready: MutableStateFlow<Boolean>,
) : AutoCloseable {
    private val mutex = Mutex()
    private val outbox = ArrayDeque<String>()
    private var eventsJob: Job? = null
    private var closed = false

    fun start() {
        eventsJob = scope.launch {
            for (event in events.outgoingEvents) {
                send(
                    buildJsonObject {
                        put("v", PROTOCOL_VERSION)
                        put("type", "event")
                        put("event", event.name)
                        put("payload", event.payload)
                    },
                )
            }
        }
    }

    fun receiveFromJavaScript(raw: String) {
        if (closed) return
        val message = runCatching { json.parseToJsonElement(raw) }.getOrNull() as? JsonObject
            ?: return

        when (message.stringField("type")) {
            "invoke" -> onInvoke(message)
            "emit" -> onEmit(message)
            "ready" -> scope.launch { markReady() }
        }
    }

    private fun onInvoke(message: JsonObject) {
        val id = message.stringField("id") ?: return
        val method = message.stringField("method") ?: return
        val args = message["args"] ?: JsonArray(emptyList())

        if (method == SYSTEM_GET_INSETS) {
            scope.launch {
                send(resultMessage(id, insets().toJson()))
            }
            return
        }

        scope.launch {
            val result = try {
                rpc.dispatch(method, args)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (throwable: Throwable) {
                send(errorMessage(id, throwable))
                return@launch
            }

            send(resultMessage(id, result))
        }
    }

    private fun onEmit(message: JsonObject) {
        val name = message.stringField("event") ?: return
        events.receive(name, message["payload"] ?: JsonNull)
    }

    private suspend fun markReady() {
        ready.value = true
        val queued = mutex.withLock {
            val pending = outbox.toList()
            outbox.clear()
            pending
        }
        queued.forEach(::deliver)
    }

    private suspend fun send(message: JsonObject) {
        val raw = message.toString()
        val deliverNow = mutex.withLock {
            if (ready.value) {
                true
            } else {
                if (outbox.size >= MAX_OUTBOX) outbox.removeFirst()
                outbox.addLast(raw)
                false
            }
        }
        if (deliverNow) deliver(raw)
    }

    private fun deliver(raw: String) {
        val literal = JsonPrimitive(raw).toString()
        try {
            webView.evaluate("window.__tri && window.__tri.__receive($literal);")
        } catch (throwable: Throwable) {
            if (config.debug) {
                println("tri: failed to deliver message: ${throwable.message}")
            }
        }
    }

    private fun resultMessage(id: String, result: JsonElement): JsonObject = buildJsonObject {
        put("v", PROTOCOL_VERSION)
        put("type", "result")
        put("id", id)
        put("result", result)
    }

    private fun errorMessage(id: String, throwable: Throwable): JsonObject {
        val rpcError = throwable as? TriRpcException
        val code = rpcError?.code ?: "INTERNAL_ERROR"
        val text = when {
            rpcError != null -> rpcError.message ?: rpcError.code
            config.debug -> throwable.message ?: throwable.toString()
            else -> "Internal runtime error"
        }
        val data = rpcError?.data

        return buildJsonObject {
            put("v", PROTOCOL_VERSION)
            put("type", "error")
            put("id", id)
            putJsonObject("error") {
                put("code", code)
                put("message", text)
                if (data != null) put("data", data)
            }
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        eventsJob?.cancel()
        eventsJob = null
        try {
            webView.close()
        } catch (_: Throwable) {
            // The native webview may already be gone during application teardown.
        }
    }

    private fun JsonObject.stringField(name: String): String? =
        (this[name] as? JsonPrimitive)?.takeIf { it.isString }?.content

    private companion object {
        const val PROTOCOL_VERSION = 1
        const val MAX_OUTBOX = 256
        const val SYSTEM_GET_INSETS = "system.getInsets"
    }
}
