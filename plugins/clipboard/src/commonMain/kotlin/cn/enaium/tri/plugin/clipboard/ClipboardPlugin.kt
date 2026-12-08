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
import com.mobilebytelabs.kmptoolkit.clipboard.Clipboard
import com.mobilebytelabs.kmptoolkit.clipboard.ClipboardManager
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
 * The backend is [ClipboardManager] from cmp-clipboard. That library resolves its platform
 * implementation itself, so no Activity or platform context has to be attached first.
 * cmp-clipboard's async forms dispatch to the main thread on Android, iOS and macOS, where
 * ClipboardManager/UIPasteboard/NSPasteboard must be touched; the sync forms do not.
 */
private class ClipboardOverride(val clipboard: Clipboard)

public class ClipboardPlugin private constructor(
    private val injectedClipboard: ClipboardOverride?,
) : TriPlugin {
    public constructor() : this(null)

    internal constructor(clipboard: Clipboard) : this(ClipboardOverride(clipboard))

    override val id: String = "clipboard"

    override fun install(context: TriPluginContext) {
        val backend = ClipboardBackend(injectedClipboard?.clipboard ?: ClipboardManager())
        context.registerClipboardApi(backend)
    }

    public companion object {
        public const val ID: String = "clipboard"
    }
}

private class ClipboardBackend(
    private val clipboard: Clipboard,
) : ClipboardApi {
    override suspend fun readText(): String? = guarded {
        clipboard.pasteAsync()
    }

    override suspend fun writeText(text: String) {
        guarded {
            // cmp-clipboard reports refused writes with false rather than an exception.
            if (!clipboard.copyAsync(text)) {
                throw TriRpcException(
                    code = "CLIPBOARD_ERROR",
                    message = "The system clipboard rejected the write",
                )
            }
        }
    }

    override suspend fun hasText(): Boolean = guarded {
        // The Clipboard interface only exposes hasText() synchronously. Reading the async value
        // preserves the "contains text" result without touching the pasteboard off-main.
        clipboard.pasteAsync() != null
    }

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
