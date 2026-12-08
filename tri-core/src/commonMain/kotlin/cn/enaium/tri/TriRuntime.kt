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
import cn.enaium.tri.json.TriJson
import cn.enaium.tri.plugin.TriPluginManager
import cn.enaium.tri.resource.TriResourceManager
import cn.enaium.tri.resource.TriResourceProvider
import cn.enaium.tri.rpc.TriRpcRouter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json

/**
 * Platform-independent application runtime.
 *
 * Create one runtime per application, register APIs, then call [start] with a platform webview.
 * Platform entry points own the window/activity/view controller; the runtime only knows the
 * [TriWebView] transport and the shared [TriResourceManager].
 */
public class TriRuntime(
    public val config: TriConfig = TriConfig(),
    resources: TriResourceProvider = TriResourceProvider.Empty,
    public val json: Json = TriJson.default,
    scope: CoroutineScope? = null,
) : AutoCloseable {
    private val ownsScope: Boolean = scope == null
    private val scope: CoroutineScope =
        scope ?: CoroutineScope(SupervisorJob() + Dispatchers.Default)

    public val resources: TriResourceManager = TriResourceManager(resources, config)
    public val rpc: TriRpcRouter = TriRpcRouter()
    public val events: TriEventBus = TriEventBus(this.scope)

    /**
     * Insets reported to JavaScript as `tri.system.getInsets()`.
     *
     * Platform adapters update this value whenever system bars or cutouts change. Setting the
     * same value twice does not emit another event.
     */
    public var insets: TriInsets = TriInsets.Zero
        set(value) {
            if (field == value) return
            field = value
            events.emit(INSETS_EVENT, value.toJson())
        }

    /** Optional runtime extensions installed by the application. */
    public val plugins: TriPluginManager = TriPluginManager(this)

    private val readyState = MutableStateFlow(false)
    /** Becomes true once the JavaScript bootstrap has completed the handshake. */
    public val ready: StateFlow<Boolean> = readyState.asStateFlow()

    /**
     * Optional platform host supplied by the platform adapter (for example, an Android Activity).
     *
     * Plugins that need a native host can read this lazily. It is intentionally typed as [Any] so
     * tri-core stays platform-independent.
     */
    public var platformContext: Any? = null

    private var bridge: TriBridge? = null
    private var closed = false

    /** The attached webview, if [start] has been called. */
    public val webView: TriWebView?
        get() = bridge?.webView

    /** Launches a coroutine on the runtime scope; it is cancelled when the runtime closes. */
    public fun launch(block: suspend CoroutineScope.() -> Unit): Job =
        scope.launch(block = block)

    /** Attaches [webView], installs the JS bootstrap and loads the entry document. */
    public fun start(webView: TriWebView) {
        check(!closed) { "TriRuntime is closed" }
        check(bridge == null) { "TriRuntime is already started" }

        val bridge = TriBridge(
            webView = webView,
            rpc = rpc,
            events = events,
            config = config,
            json = json,
            scope = scope,
            insets = { insets },
            ready = readyState,
        )
        this.bridge = bridge

        webView.installBootstrap(TriBootstrap.script())
        webView.setMessageHandler(bridge::receiveFromJavaScript)
        bridge.start()

        webView.load(config.devServerUrl ?: webView.entryUrl(config))
    }

    public companion object {
        /** Built-in event emitted when [insets] changes. */
        public const val INSETS_EVENT: String = "tri:insets"
    }

    override fun close() {
        if (closed) return
        closed = true
        plugins.close()
        bridge?.close()
        bridge = null
        readyState.value = false
        if (ownsScope) scope.cancel()
    }
}
