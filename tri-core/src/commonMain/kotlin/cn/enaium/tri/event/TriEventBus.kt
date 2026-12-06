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

package cn.enaium.tri.event

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull

/** Handle returned by [TriEventBus.on]. */
public fun interface TriSubscription {
    public fun cancel()
}

/**
 * Bidirectional event bus between Kotlin and JavaScript.
 *
 * Events emitted before the bridge starts are buffered, so the handshake does not race with
 * application startup. Local listeners are invoked serially on the runtime scope.
 */
public class TriEventBus internal constructor(
    scope: CoroutineScope,
) {
    internal data class Event(
        val name: String,
        val payload: JsonElement,
        val fromJavaScript: Boolean,
    )

    private val outgoing = Channel<Event>(
        capacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    private val local = Channel<Event>(
        capacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    private val listeners = MutableStateFlow<Map<String, List<(JsonElement) -> Unit>>>(emptyMap())

    internal val outgoingEvents: ReceiveChannel<Event> = outgoing

    init {
        scope.launch {
            for (event in local) {
                val handlers = listeners.value[event.name] ?: continue
                for (handler in handlers) {
                    try {
                        handler(event.payload)
                    } catch (_: Throwable) {
                        // A failing listener must not stop delivery to the remaining listeners.
                    }
                }
            }
        }
    }

    /** Emits an event to JavaScript and to local listeners. */
    public fun emit(name: String, payload: JsonElement = JsonNull): Boolean {
        require(name.isNotBlank()) { "Event name must not be blank" }
        val event = Event(name, payload, fromJavaScript = false)
        local.trySend(event)
        return outgoing.trySend(event).isSuccess
    }

    internal fun receive(name: String, payload: JsonElement) {
        local.trySend(Event(name, payload, fromJavaScript = true))
    }

    /** Listens to events from both JavaScript and Kotlin. */
    public fun on(name: String, handler: (JsonElement) -> Unit): TriSubscription {
        require(name.isNotBlank()) { "Event name must not be blank" }
        listeners.update { current ->
            current + (name to (current[name].orEmpty() + handler))
        }
        return TriSubscription {
            listeners.update { current ->
                val remaining = current[name].orEmpty().filterNot { it === handler }
                if (remaining.isEmpty()) current - name else current + (name to remaining)
            }
        }
    }
}
