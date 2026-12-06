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

/**
 * The transport contract every platform webview implements.
 *
 * A platform adapter wraps its native webview and delegates to [TriRuntime]. The adapter is
 * responsible for marshalling every call onto its UI thread; implementations must be safe to call
 * from any coroutine dispatcher.
 *
 * [installBootstrap] must take effect before [load] is called. On WebKit this means a user script
 * injected at document start; on Android it means `addDocumentStartJavaScript`; on desktop it means
 * `Webview.inject(..., ScriptTime.CREATION)`.
 */
public interface TriWebView {
    /** Installs [script] so it runs before any page script. May be called only once. */
    public fun installBootstrap(script: String)

    /** Registers the sink for JSON messages sent from JavaScript to Kotlin. */
    public fun setMessageHandler(handler: (String) -> Unit)

    /** Evaluates [script] in the page. Called with JSON payloads already escaped. */
    public fun evaluate(script: String)

    /** Navigates to [url]. */
    public fun load(url: String)

    /** URL of the embedded entry document for [config]. */
    public fun entryUrl(config: TriConfig): String

    /** Releases the native webview. */
    public fun close()
}
