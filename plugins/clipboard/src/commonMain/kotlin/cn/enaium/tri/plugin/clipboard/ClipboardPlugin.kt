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

import cn.enaium.tri.plugin.TriPlugin
import cn.enaium.tri.plugin.TriPluginContext
import cn.enaium.tri.rpc.TriRpcException
import klip.Clipboard
import kotlinx.coroutines.CancellationException

/**
 * Exposes plain-text system clipboard access to JavaScript.
 *
 * RPC methods:
 *
 * | Method | Arguments | Result |
 * | --- | --- | --- |
 * | `plugin.clipboard.readText` | none | string or null |
 * | `plugin.clipboard.writeText` | `text` | null |
 * | `plugin.clipboard.hasText` | none | boolean |
 *
 * The system clipboard is created lazily, so a platform host (an Activity on Android) may be set
 * after the plugin is installed but before the first RPC call.
 */
private class ClipboardOverride(val clipboard: Clipboard)

public class ClipboardPlugin private constructor(
    private val injectedClipboard: ClipboardOverride?,
) : TriPlugin {
    public constructor() : this(null)

    internal constructor(clipboard: Clipboard) : this(ClipboardOverride(clipboard))

    override val id: String = "clipboard"

    override fun install(context: TriPluginContext) {
        val backend = ClipboardBackend(context, injectedClipboard?.clipboard)
        context.registerClipboardApi(backend)
    }

    public companion object {
        public const val ID: String = "clipboard"
    }
}

private class ClipboardBackend(
    private val context: TriPluginContext,
    injectedClipboard: Clipboard?,
) : ClipboardApi {
    private var clipboard: Clipboard? = injectedClipboard

    override suspend fun readText(): String? = guarded {
        clipboard().entry()?.asText
    }

    override suspend fun writeText(text: String) {
        guarded { clipboard().set(text) }
    }

    override suspend fun hasText(): Boolean = guarded {
        clipboard().entry()?.asText != null
    }

    private fun clipboard(): Clipboard =
        clipboard ?: platformClipboard(context.runtime.platformContext).also { clipboard = it }

    private suspend fun <T> guarded(block: suspend () -> T): T =
        try {
            block()
        } catch (error: TriRpcException) {
            throw error
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            throw TriRpcException(
                code = "CLIPBOARD_ERROR",
                message = error.message ?: "Clipboard operation failed",
                cause = error,
            )
        }
}

internal expect fun platformClipboard(host: Any?): Clipboard
