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

package cn.enaium.tri.ios

import cn.enaium.tri.TriConfig
import cn.enaium.tri.TriRuntime
import cn.enaium.tri.TriWebView
import cn.enaium.tri.resource.TriResourceManager
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSURL
import platform.Foundation.NSURLRequest
import platform.Foundation.create
import platform.UIKit.UIAlertAction
import platform.UIKit.UIAlertActionStyleDefault
import platform.UIKit.UIAlertController
import platform.UIKit.UIAlertControllerStyleAlert
import platform.UIKit.UIViewAutoresizingFlexibleHeight
import platform.UIKit.UIViewAutoresizingFlexibleWidth
import platform.UIKit.UIViewController
import platform.WebKit.WKFrameInfo
import platform.WebKit.WKScriptMessage
import platform.WebKit.WKScriptMessageHandlerProtocol
import platform.WebKit.WKURLSchemeHandlerProtocol
import platform.WebKit.WKURLSchemeTaskProtocol
import platform.WebKit.WKUserContentController
import platform.WebKit.WKUserScript
import platform.WebKit.WKUserScriptInjectionTime
import platform.WebKit.WKUIDelegateProtocol
import platform.WebKit.WKWebView
import platform.WebKit.WKWebViewConfiguration
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/**
 * iOS [TriWebView] backed by `WKWebView`.
 *
 * Resources are served through a `WKURLSchemeHandler` registered for [TriConfig.scheme], messages
 * arrive through `WKScriptMessageHandler`. The webview is added to the controller's view and
 * resized automatically. Back/forward edge-swipe navigation is enabled.
 *
 * Create this on the main thread, call [TriRuntime.start], then load normally.
 */
@OptIn(ExperimentalForeignApi::class)
public class TriIosWebView(
    viewController: UIViewController,
    public val triConfig: TriConfig,
    private val resources: TriResourceManager,
) : TriWebView {
    private val contentController = WKUserContentController()
    private val messageHandler = ScriptMessageHandler { message ->
        onMessage?.invoke(message)
    }
    private val alertDelegate = AlertUIDelegate()
    private val schemeHandler = SchemeHandler(resources, triConfig.debug)
    private val configuration = WKWebViewConfiguration().apply {
        userContentController = contentController
        setURLSchemeHandler(schemeHandler, forURLScheme = triConfig.scheme)
    }

    public val webView: WKWebView = WKWebView(
        frame = viewController.view.bounds,
        configuration = configuration,
    )

    private var onMessage: ((String) -> Unit)? = null
    private var closed = false

    init {
        contentController.addScriptMessageHandler(messageHandler, name = MESSAGE_HANDLER)
        // WKWebView ignores alert() without a UIDelegate; keep the delegate strongly referenced.
        webView.UIDelegate = alertDelegate
        // Enable the standard iOS edge-swipe history gesture.
        webView.allowsBackForwardNavigationGestures = true
        webView.autoresizingMask =
            UIViewAutoresizingFlexibleWidth or UIViewAutoresizingFlexibleHeight
        viewController.view.addSubview(webView)
    }

    override fun installBootstrap(script: String) {
        val userScript = WKUserScript(
            source = script,
            injectionTime = WKUserScriptInjectionTime.WKUserScriptInjectionTimeAtDocumentStart,
            forMainFrameOnly = true,
        )
        onMain {
            contentController.addUserScript(userScript)
        }
    }

    override fun setMessageHandler(handler: (String) -> Unit) {
        onMessage = handler
    }

    override fun evaluate(script: String) {
        onMain {
            webView.evaluateJavaScript(script, completionHandler = null)
        }
    }

    override fun load(url: String) {
        onMain {
            val nsUrl = NSURL(string = url)
            webView.loadRequest(NSURLRequest(uRL = nsUrl))
        }
    }

    override fun entryUrl(config: TriConfig): String = config.entryUrl()

    override fun close() {
        if (closed) return
        closed = true
        onMain {
            contentController.removeScriptMessageHandlerForName(MESSAGE_HANDLER)
            webView.UIDelegate = null
            webView.stopLoading()
            webView.removeFromSuperview()
        }
    }

    private fun onMain(block: () -> Unit) {
        dispatch_async(dispatch_get_main_queue(), block)
    }
}

/**
 * Presents JavaScript `alert()` messages with a native `UIAlertController`.
 *
 * WKWebView's `UIDelegate` is weak, so [TriIosWebView] keeps this instance alive. The completion
 * handler must run exactly once; it is called from the OK action, or immediately when no view
 * controller is available to present the alert.
 */
@OptIn(ExperimentalForeignApi::class)
private class AlertUIDelegate : NSObject(), WKUIDelegateProtocol {
    @ObjCSignatureOverride
    override fun webView(
        webView: WKWebView,
        runJavaScriptAlertPanelWithMessage: String,
        initiatedByFrame: WKFrameInfo,
        completionHandler: () -> Unit,
    ) {
        val root = webView.window?.rootViewController
        if (root == null) {
            completionHandler()
            return
        }
        var controller: UIViewController = root
        while (true) {
            controller = controller.presentedViewController ?: break
        }

        val alert = UIAlertController.alertControllerWithTitle(
            webView.title?.takeIf { it.isNotBlank() } ?: "JavaScript",
            runJavaScriptAlertPanelWithMessage,
            UIAlertControllerStyleAlert,
        )
        alert.addAction(
            UIAlertAction.actionWithTitle("OK", UIAlertActionStyleDefault) {
                completionHandler()
            },
        )
        controller.presentViewController(alert, animated = true, completion = null)
    }
}

private class ScriptMessageHandler(
    private val onMessage: (String) -> Unit,
) : NSObject(), WKScriptMessageHandlerProtocol {
    override fun userContentController(
        userContentController: WKUserContentController,
        didReceiveScriptMessage: WKScriptMessage,
    ) {
        val body = didReceiveScriptMessage.body as? String ?: return
        onMessage(body)
    }
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private class SchemeHandler(
    private val resources: TriResourceManager,
    private val debug: Boolean,
) : NSObject(), WKURLSchemeHandlerProtocol {
    @ObjCSignatureOverride
    override fun webView(webView: WKWebView, startURLSchemeTask: WKURLSchemeTaskProtocol) {
        val url = startURLSchemeTask.request.URL
        if (url == null) {
            startURLSchemeTask.didFailWithError(error("Invalid URL"))
            return
        }

        val resource = resources.resolve(url.path ?: "/")
        if (resource == null) {
            respond(
                task = startURLSchemeTask,
                url = url,
                bytes = "Not Found".encodeToByteArray(),
                mime = "text/plain; charset=utf-8",
                status = 404,
            )
        } else {
            respond(
                task = startURLSchemeTask,
                url = url,
                bytes = resource.bytes,
                mime = resource.mimeType ?: "application/octet-stream",
                status = 200,
            )
        }
    }

    @ObjCSignatureOverride
    override fun webView(webView: WKWebView, stopURLSchemeTask: WKURLSchemeTaskProtocol) {
        // Resource resolution is synchronous, so there is nothing to cancel.
    }

    private fun respond(
        task: WKURLSchemeTaskProtocol,
        url: NSURL,
        bytes: ByteArray,
        mime: String,
        status: Long,
    ) {
        val response = NSHTTPURLResponse(
            uRL = url,
            statusCode = status,
            HTTPVersion = "HTTP/1.1",
            headerFields = mapOf(
                "Content-Type" to mime,
                "Content-Length" to bytes.size.toString(),
                "Cache-Control" to if (debug) "no-store" else "no-cache",
            ),
        )
        task.didReceiveResponse(response)
        task.didReceiveData(bytes.toNSData())
        task.didFinish()
    }

    private fun error(message: String): NSError =
        NSError(domain = "cn.enaium.tri", code = -1, userInfo = mapOf("message" to message))

    private fun ByteArray.toNSData(): NSData {
        if (isEmpty()) return NSData.create(bytes = null, length = 0u)
        return usePinned { pinned ->
            NSData.create(bytes = pinned.addressOf(0), length = size.toULong())
        }
    }
}

private const val MESSAGE_HANDLER = "tri"

/** Creates a [TriIosWebView], adds it to [viewController] and starts [this] runtime. */
@OptIn(ExperimentalForeignApi::class)
public fun TriRuntime.start(viewController: UIViewController): TriIosWebView {
    val webView = TriIosWebView(viewController, config, resources)
    start(webView)
    return webView
}
