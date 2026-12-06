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

package cn.enaium.tri.rpc

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.JsonElement

/** A suspend function exposed to JavaScript. */
public fun interface TriRpcHandler {
    public suspend fun invoke(args: JsonElement): JsonElement
}

/** Method registration and dispatch surface used by generated adapters and the bridge. */
public interface TriRpcRegistry {
    public fun register(name: String, handler: TriRpcHandler)
    public fun unregister(name: String)
    public suspend fun dispatch(method: String, args: JsonElement): JsonElement
}

/** Error reported to JavaScript as a structured RPC failure. */
public class TriRpcException(
    public val code: String,
    message: String,
    public val data: JsonElement? = null,
    cause: Throwable? = null,
) : RuntimeException(message, cause)

/**
 * Default registry and dispatcher.
 *
 * Registration is safe at any time; dispatch reads an immutable snapshot.
 */
public class TriRpcRouter : TriRpcRegistry {
    private val handlers = MutableStateFlow<Map<String, TriRpcHandler>>(emptyMap())

    override fun register(name: String, handler: TriRpcHandler) {
        require(name.isNotBlank()) { "RPC name must not be blank" }
        handlers.update { it + (name to handler) }
    }

    override fun unregister(name: String) {
        handlers.update { it - name }
    }

    public fun registeredMethods(): Set<String> = handlers.value.keys

    override suspend fun dispatch(method: String, args: JsonElement): JsonElement {
        val handler = handlers.value[method]
            ?: throw TriRpcException("METHOD_NOT_FOUND", "No RPC method registered as '$method'")
        return handler.invoke(args)
    }
}

/** Implemented by KSP-generated adapters. */
public interface TriApiAdapter<T : Any> {
    public val apiName: String
    public fun register(registry: TriRpcRegistry, api: T)
}
