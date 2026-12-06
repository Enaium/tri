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

package cn.enaium.tri.desktop

import cn.enaium.saucer.Application
import cn.enaium.saucer.Decoration
import cn.enaium.saucer.Icon
import cn.enaium.saucer.SchemeError
import cn.enaium.saucer.SchemeResponse
import cn.enaium.saucer.ScriptTime
import cn.enaium.saucer.Size
import cn.enaium.saucer.Status
import cn.enaium.saucer.Webview
import cn.enaium.saucer.WebviewOptions
import cn.enaium.saucer.Window
import cn.enaium.tri.TriConfig
import cn.enaium.tri.TriRuntime
import cn.enaium.tri.TriWebView

/** A [TriWebView] backed by saucer-kmp. */
public class SaucerTriWebView(
    private val application: Application,
    private val webview: Webview,
) : TriWebView {
    override fun installBootstrap(script: String) {
        webview.inject(
            script,
            time = ScriptTime.CREATION,
            noFrames = true,
            clearable = false,
        )
    }

    override fun setMessageHandler(handler: (String) -> Unit) {
        webview.onMessage {
            handler(it)
            Status.HANDLED
        }
    }

    override fun evaluate(script: String) {
        application.post { webview.execute(script) }
    }

    override fun load(url: String) {
        application.post { webview.setUrl(url) }
    }

    override fun entryUrl(config: TriConfig): String = config.entryUrl()

    override fun close() {
        webview.close()
    }
}

/**
 * Desktop application host: creates the saucer application, window, webview and the custom scheme
 * handler that serves [TriRuntime.resources].
 *
 * ```kotlin
 * fun main() {
 *     TriDesktopApplication(runtime = TriRuntime(resources = provider)).run {
 *         // register APIs
 *     }
 * }
 * ```
 *
 * [run] blocks on the platform event loop. The same class is used by the JVM target (with
 * `-XstartOnFirstThread` on macOS) and by Kotlin/Native targets.
 */
public class TriDesktopApplication(
    public val runtime: TriRuntime,
    public val config: TriDesktopConfig = TriDesktopConfig(),
) : AutoCloseable {
    private var application: Application? = null
    private var window: Window? = null
    private var icon: Icon? = null
    private var closed = false

    public fun run(onReady: TriRuntime.() -> Unit = {}): Int {
        check(!closed) { "TriDesktopApplication is closed" }
        if (runtime.config.devServerUrl == null) {
            cn.enaium.saucer.Saucer.registerScheme(runtime.config.scheme)
        }

        val application = Application.create(
            config.applicationId,
            quitOnLastWindowClosed = config.quitOnLastWindowClosed,
        )
        this.application = application

        var exitCode = 0
        try {
            exitCode = application.run {
                val window = Window.create(application)
                this@TriDesktopApplication.window = window
                window.title = config.title
                window.size = Size(config.width, config.height)
                window.setResizable(config.resizable)
                window.setAlwaysOnTop(config.alwaysOnTop)
                if (config.frameless) {
                    window.decorations = Decoration.NONE
                }
                config.minWidth?.let { width ->
                    window.minSize = Size(width, config.minHeight ?: 0)
                }
                config.maxWidth?.let { width ->
                    window.maxSize = Size(width, config.maxHeight ?: Int.MAX_VALUE)
                }
                config.icon?.let { bytes ->
                    val icon = Icon.fromBytes(bytes)
                    this@TriDesktopApplication.icon = icon
                    window.setIcon(icon)
                }

                val webview = Webview.create(window, WebviewOptions())
                webview.setDevTools(config.devTools || runtime.config.debug)
                webview.setContextMenu(config.contextMenu)

                if (runtime.config.devServerUrl == null) {
                    webview.handleScheme(runtime.config.scheme) { request, executor ->
                        var response: SchemeResponse? = null
                        try {
                            val url = request.url
                            val path = try {
                                url.path.ifEmpty { "/" }
                            } finally {
                                url.close()
                            }
                            val resource = runtime.resources.resolve(path)
                            if (resource == null) {
                                response = SchemeResponse.create(
                                    "Not Found".encodeToByteArray(),
                                    "text/plain; charset=utf-8",
                                )
                                response.status(404)
                            } else {
                                response = SchemeResponse.create(
                                    resource.bytes,
                                    resource.mimeType ?: "application/octet-stream",
                                )
                                response.status(200)
                                response.header(
                                    "Cache-Control",
                                    if (runtime.config.debug) "no-store" else "no-cache",
                                )
                            }
                            executor.accept(response)
                        } catch (throwable: Throwable) {
                            executor.reject(SchemeError.FAILED)
                        } finally {
                            response?.close()
                        }
                    }
                }

                runtime.start(SaucerTriWebView(application, webview))
                runtime.onReady()
                window.show()
            }
        } finally {
            cleanup()
        }
        return exitCode
    }

    private fun cleanup() {
        closeQuietly { runtime.close() }
        closeQuietly { window?.close() }
        closeQuietly { icon?.close() }
        closeQuietly { application?.close() }
        window = null
        icon = null
        application = null
    }

    override fun close() {
        if (closed) return
        closed = true
        closeQuietly { application?.quit() }
        cleanup()
    }

    private inline fun closeQuietly(block: () -> Unit) {
        try {
            block()
        } catch (_: Throwable) {
            // Teardown order is platform dependent; a failing step must not leak resources.
        }
    }
}
