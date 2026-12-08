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
import android.net.Uri
import android.webkit.JsResult
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import cn.enaium.tri.TriConfig
import cn.enaium.tri.resource.TriResourceManager
import java.io.ByteArrayInputStream

/**
 * Android [TriWebView] using `WebViewAssetLoader` for resources and `WebMessageListener` for RPC.
 *
 * The host activity is responsible for adding [view] to its layout and for calling
 * [TriRuntime.start] before the page is loaded. Add `android:usesCleartextTraffic="true"` for
 * Vite dev-server URLs.
 */
public class TriAndroidWebView(
    context: Context,
    public val triConfig: TriConfig,
    private val resources: TriResourceManager,
) : TriAndroidWebViewStrategy {
    override val view: WebView = WebView(context)

    private val assetLoader: WebViewAssetLoader = WebViewAssetLoader.Builder()
        .setDomain(triConfig.androidAssetDomain)
        .addPathHandler("/", ResourcePathHandler(resources, triConfig.debug))
        .build()

    private var messageListener: WebViewCompat.WebMessageListener? = null
    private var scriptHandler: ScriptHandler? = null
    private var bootstrap: String? = null
    private var fallbackInjection = false
    private var alertDialog: AlertDialog? = null
    private var closed = false

    init {
        WebView.setWebContentsDebuggingEnabled(triConfig.debug)
        view.settings.javaScriptEnabled = true
        view.settings.domStorageEnabled = true
        view.settings.allowFileAccess = false
        view.settings.allowContentAccess = false

        // WebView ignores JavaScript alert() unless a WebChromeClient consumes the callback.
        view.webChromeClient = object : WebChromeClient() {
            override fun onJsAlert(
                view: WebView?,
                url: String?,
                message: String?,
                result: JsResult?,
            ): Boolean {
                if (view == null || result == null) return false
                showAlert(view, message.orEmpty(), result)
                return true
            }
        }

        view.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest,
            ): WebResourceResponse? = assetLoader.shouldInterceptRequest(request.url)

            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                super.onPageStarted(view, url, favicon)
                if (fallbackInjection) {
                    view?.evaluateJavascript(bootstrap.orEmpty(), null)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (fallbackInjection) {
                    view?.evaluateJavascript(bootstrap.orEmpty(), null)
                }
            }
        }
    }

    override val canGoBack: Boolean
        get() = view.canGoBack()

    override fun goBack() {
        view.goBack()
    }

    override fun installBootstrap(script: String) {
        bootstrap = script
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            scriptHandler = WebViewCompat.addDocumentStartJavaScript(
                view,
                script,
                allowedOrigins(),
            )
        } else {
            fallbackInjection = true
        }
    }

    override fun setMessageHandler(handler: (String) -> Unit) {
        check(WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            "tri: WebMessageListener is not supported by this WebView; update Android System WebView"
        }

        val listener = object : WebViewCompat.WebMessageListener {
            override fun onPostMessage(
                view: WebView,
                message: androidx.webkit.WebMessageCompat,
                sourceOrigin: Uri,
                isMainFrame: Boolean,
                replyProxy: androidx.webkit.JavaScriptReplyProxy,
            ) {
                if (!isMainFrame) return
                message.data?.let(handler)
            }
        }
        messageListener = listener
        WebViewCompat.addWebMessageListener(view, JS_OBJECT, allowedOrigins(), listener)
    }

    override fun evaluate(script: String) {
        view.post { view.evaluateJavascript(script, null) }
    }

    override fun load(url: String) {
        view.post { view.loadUrl(url) }
    }

    override fun entryUrl(config: TriConfig): String =
        "https://${config.androidAssetDomain}/${config.entry}"

    override fun close() {
        if (closed) return
        closed = true
        scriptHandler?.remove()
        scriptHandler = null
        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            runCatching { WebViewCompat.removeWebMessageListener(view, JS_OBJECT) }
        }
        messageListener = null
        alertDialog?.dismiss()
        alertDialog = null
        view.post { runCatching { view.destroy() } }
    }

    private fun showAlert(view: WebView, message: String, result: JsResult) {
        val dialog = AlertDialog.Builder(view.context)
            .setMessage(message)
            .setPositiveButton(android.R.string.ok) { _, _ -> result.confirm() }
            .setOnCancelListener { result.cancel() }
            .create()
        dialog.setOnDismissListener {
            if (alertDialog === dialog) alertDialog = null
        }
        alertDialog = dialog
        try {
            dialog.show()
        } catch (_: Throwable) {
            // The host activity can be finishing; resolve the JS callback instead of crashing.
            alertDialog = null
            result.cancel()
        }
    }

    private fun allowedOrigins(): Set<String> {
        val origins = linkedSetOf("https://${triConfig.androidAssetDomain}")
        triConfig.devServerUrl?.let { origins.add(originOf(it)) }
        return origins
    }

    private fun originOf(url: String): String {
        val uri = Uri.parse(url)
        val port = if (uri.port == -1) "" else ":${uri.port}"
        return "${uri.scheme}://${uri.host}$port"
    }

    private companion object {
        const val JS_OBJECT = "triHost"
    }
}

private class ResourcePathHandler(
    private val resources: TriResourceManager,
    private val debug: Boolean,
) : WebViewAssetLoader.PathHandler {
    override fun handle(path: String): WebResourceResponse {
        val resource = resources.resolve(path)
            ?: return WebResourceResponse(
                "text/plain",
                "utf-8",
                404,
                "Not Found",
                emptyMap(),
                ByteArrayInputStream("Not Found".encodeToByteArray()),
            )

        val mime = resource.mimeType ?: "application/octet-stream"
        val parts = mime.split(';', limit = 2)
        val encoding = parts.getOrNull(1)
            ?.trim()
            ?.substringAfter("charset=", "")
            ?.takeIf { it.isNotEmpty() }

        return WebResourceResponse(
            parts.first(),
            encoding,
            200,
            "OK",
            mapOf("Cache-Control" to if (debug) "no-store" else "no-cache"),
            ByteArrayInputStream(resource.bytes),
        )
    }
}
