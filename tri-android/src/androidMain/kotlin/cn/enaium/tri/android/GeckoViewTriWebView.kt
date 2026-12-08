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

package cn.enaium.tri.android

import android.app.AlertDialog
import android.content.Context
import android.view.View
import cn.enaium.tri.TriConfig
import org.json.JSONObject
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.WebExtension

/**
 * Opt-in Android [TriAndroidWebViewStrategy] backed by Mozilla GeckoView.
 *
 * GeckoView is a compileOnly dependency of `tri-android`; applications that select this strategy
 * must add the universal `org.mozilla.geckoview:geckoview` artifact themselves.
 *
 * The frontend is loaded as a built-in WebExtension from `assets/tri-gecko/`. The extension page
 * reads `index.html` from the same asset folder and uses a native message port for the Tri bridge.
 * Applications copy their built web app into `assets/tri-gecko/`; the AAR supplies the extension
 * manifest and loader.
 */
public class GeckoViewTriWebView(
    context: Context,
    private val config: TriConfig,
) : TriAndroidWebViewStrategy {
    private val activityContext: Context = context
    private var bootstrap: String? = null
    private var messageHandler: ((String) -> Unit)? = null
    @Volatile
    private var nativePort: WebExtension.Port? = null
    private var extensionBaseUrl: String? = null
    private var pendingLoad = false
    @Volatile
    private var portReady = false
    private val pendingScripts = ArrayDeque<String>()
    private var backAvailable = false
    private var alertDialog: AlertDialog? = null
    @Volatile
    private var closed = false

    private val runtime: GeckoRuntime = GeckoRuntimeHolder.get(context.applicationContext, config.debug)
    private val session: GeckoSession = GeckoSession()

    override val view: View = GeckoView(context)

    private val extensionDelegate = object : WebExtension.MessageDelegate {
        override fun onConnect(port: WebExtension.Port) {
            nativePort = port
            portReady = false
            port.setDelegate(object : WebExtension.PortDelegate {
                override fun onPortMessage(message: Any, port: WebExtension.Port) {
                    val json = message as? JSONObject ?: return
                    if (json.optString("type") == "ready") {
                        portReady = true
                        sendBootstrap(port)
                        flushPendingScripts(port)
                        return
                    }
                    val data = json.optString("data", "")
                    if (data.isNotEmpty()) messageHandler?.invoke(data)
                }

                override fun onDisconnect(port: WebExtension.Port) {
                    if (nativePort === port) {
                        nativePort = null
                        portReady = false
                    }
                }
            })
        }

        override fun onMessage(
            nativeApp: String,
            message: Any,
            sender: WebExtension.MessageSender,
        ): GeckoResult<Any>? {
            val data = (message as? JSONObject)?.optString("data", "").orEmpty()
            if (data.isNotEmpty()) messageHandler?.invoke(data)
            return null
        }
    }


    init {
        session.contentDelegate = object : GeckoSession.ContentDelegate {}
        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                backAvailable = canGoBack
            }

            override fun onLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest,
            ): GeckoResult<AllowOrDeny>? = GeckoResult.fromValue(AllowOrDeny.ALLOW)
        }
        session.promptDelegate = object : GeckoSession.PromptDelegate {
            override fun onAlertPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.AlertPrompt,
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse>? {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                view.post {
                    val dialog = AlertDialog.Builder(activityContext)
                        .setMessage(prompt.message)
                        .setPositiveButton(android.R.string.ok) { _, _ -> result.complete(prompt.dismiss()) }
                        .setOnCancelListener { result.complete(prompt.dismiss()) }
                        .create()
                    alertDialog?.dismiss()
                    alertDialog = dialog
                    dialog.show()
                }
                return result
            }
        }

        session.open(runtime)
        (view as GeckoView).setSession(session)

        if (config.devServerUrl != null) {
            throw IllegalStateException(
                "GeckoViewTriWebView uses an APK WebExtension and does not support devServerUrl",
            )
        }

        runtime.webExtensionController
            .ensureBuiltIn(EXTENSION_PATH, EXTENSION_ID)
            .accept(
                { extension ->
                    view.post {
                        if (closed) return@post
                        val installed = extension ?: return@post
                        installed.setMessageDelegate(extensionDelegate, NATIVE_APP)
                        // The extension loader page runs in this GeckoSession, so the session
                        // controller is consulted before the extension-level delegate.
                        session.webExtensionController.setMessageDelegate(
                            installed,
                            extensionDelegate,
                            NATIVE_APP,
                        )
                        extensionBaseUrl = installed.metaData.baseUrl
                        if (pendingLoad) loadExtensionPage()
                    }
                },
                { error ->
                    if (config.debug) {
                        println("tri: GeckoView extension installation failed: ${error?.message}")
                    }
                },
            )
    }

    override fun installBootstrap(script: String) {
        bootstrap = script
        if (portReady) nativePort?.let { sendBootstrap(it) }
    }

    override fun setMessageHandler(handler: (String) -> Unit) {
        messageHandler = handler
    }

    override fun evaluate(script: String) {
        val port = nativePort
        if (port == null) {
            synchronized(pendingScripts) {
                if (pendingScripts.size >= PENDING_LIMIT) pendingScripts.removeFirst()
                pendingScripts.addLast(script)
            }
        } else {
            sendEval(port, script)
        }
    }

    override fun load(url: String) {
        pendingLoad = true
        if (extensionBaseUrl != null) loadExtensionPage()
    }

    override fun entryUrl(config: TriConfig): String =
        extensionBaseUrl?.let { extensionUrl(it, LOADER) } ?: "about:blank"

    override val canGoBack: Boolean
        get() = backAvailable

    override fun goBack() {
        if (closed) return
        session.goBack()
    }

    override fun onPause() {
        if (closed) return
        session.setActive(false)
    }

    override fun onResume() {
        if (closed) return
        session.setActive(true)
    }

    override fun close() {
        if (closed) return
        closed = true
        runCatching { nativePort?.disconnect() }
        nativePort = null
        portReady = false
        alertDialog?.dismiss()
        alertDialog = null
        view.post { session.close() }
    }

    private fun loadExtensionPage() {
        val base = extensionBaseUrl ?: return
        pendingLoad = false
        val query = java.net.URLEncoder.encode(config.entry, Charsets.UTF_8.name())
        session.loadUri("${extensionUrl(base, LOADER)}?entry=$query")
    }

    private fun extensionUrl(base: String, path: String): String =
        base.trimEnd('/') + "/" + path.removePrefix("/")

    private fun sendBootstrap(port: WebExtension.Port) {
        if (!portReady) return
        val script = bootstrap ?: return
        val message = JSONObject()
            .put("type", "bootstrap")
            .put("script", script)
            .put("entry", config.entry)
        view.post { runCatching { port.postMessage(message) } }
    }

    private fun sendEval(port: WebExtension.Port, script: String) {
        val message = JSONObject().put("type", "eval").put("script", script)
        view.post { runCatching { port.postMessage(message) } }
    }

    private fun flushPendingScripts(port: WebExtension.Port) {
        val scripts = synchronized(pendingScripts) {
            val copy = pendingScripts.toList()
            pendingScripts.clear()
            copy
        }
        scripts.forEach { sendEval(port, it) }
    }

    private object GeckoRuntimeHolder {
        @Volatile
        private var instance: GeckoRuntime? = null

        fun get(context: Context, debug: Boolean): GeckoRuntime =
            instance ?: synchronized(this) {
                instance ?: GeckoRuntime.create(
                    context,
                    GeckoRuntimeSettings.Builder()
                        .consoleOutput(debug)
                        .remoteDebuggingEnabled(debug)
                        .build(),
                ).also { instance = it }
            }
    }

    private companion object {
        const val EXTENSION_PATH = "resource://android/assets/tri-gecko/"
        const val EXTENSION_ID = "tri-gecko@enaium.cn"
        const val NATIVE_APP = "tri"
        const val LOADER = "tri-loader.html"
        const val PENDING_LIMIT = 64
    }
}
