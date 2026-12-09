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
import cn.enaium.tri.menu.TriMenu
import cn.enaium.tri.rpc.TriRpcException
import cn.enaium.tri.rpc.TriRpcHandler
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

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
    private var webview: Webview? = null
    private var icon: Icon? = null
    private var closed = false
    private var customMenu: TriMenu? = null
    private var desiredTitle: String = config.title

    init {
        runtime.rpc.register(WINDOW_SET_TITLE, TriRpcHandler { args ->
            val title = (args as? JsonArray)?.firstOrNull() as? JsonPrimitive
            if (title == null || !title.isString) {
                throw TriRpcException("INVALID_ARGUMENT", "window.setTitle expects a title string")
            }
            setTitle(title.content)
            JsonNull
        })
        runtime.rpc.register(MENU_SET, TriRpcHandler { args ->
            val payload = (args as? JsonArray)?.firstOrNull()
                ?: throw TriRpcException("INVALID_ARGUMENT", "menu.set expects a menu specification")
            val menu = try {
                parseNativeMenu(payload)
            } catch (throwable: Throwable) {
                throw TriRpcException("INVALID_ARGUMENT", throwable.message ?: "invalid menu", cause = throwable)
            }
            setMenu(menu)
            JsonNull
        })
        runtime.rpc.register(MENU_CLEAR, TriRpcHandler {
            clearMenu()
            JsonNull
        })
    }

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
                window.title = desiredTitle
                window.size = Size(config.width, config.height)
                window.setResizable(config.resizable)
                // Saucer's Cocoa setter maps false to kCGNormalWindowLevelKey (the enum key value 4)
                // instead of the normal window level. Leave the native default alone unless opt-in.
                if (config.alwaysOnTop) {
                    window.setAlwaysOnTop(true)
                }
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
                this@TriDesktopApplication.webview = webview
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

                window.onResize { size ->
                    runtime.events.emit(
                        WINDOW_RESIZED_EVENT,
                        buildJsonObject {
                            put("width", size.width)
                            put("height", size.height)
                        },
                    )
                }
                window.onFocus { focused ->
                    runtime.events.emit(
                        if (focused) WINDOW_FOCUS_EVENT else WINDOW_BLUR_EVENT,
                        buildJsonObject { put("focused", focused) },
                    )
                }
                window.onMinimize { minimized ->
                    runtime.events.emit(
                        WINDOW_MINIMIZED_EVENT,
                        buildJsonObject { put("minimized", minimized) },
                    )
                }
                window.onMaximize { maximized ->
                    runtime.events.emit(
                        WINDOW_MAXIMIZED_EVENT,
                        buildJsonObject { put("maximized", maximized) },
                    )
                }
                window.onDecorated { decoration ->
                    runtime.events.emit(
                        WINDOW_DECORATED_EVENT,
                        buildJsonObject {
                            put("decoration", decoration.name)
                            put("value", decoration.value)
                        },
                    )
                }
                window.onClosed {
                    runtime.events.emit(WINDOW_DESTROYED_EVENT)
                }

                window.show()
                runtime.events.emit(WINDOW_CREATED_EVENT)

                // NSApplication installs its default menu while activating the window, so the
                // custom menu has to be applied after the window is visible.
                val menu = customMenu ?: config.menu
                if (menu != null) {
                    application.post { installCustomMenu(menu) }
                }
            }
        } finally {
            cleanup()
        }
        return exitCode
    }

    /**
     * Changes the native window title.
     *
     * This may be called before [run]; the title is applied when the window is created. Once the
     * window exists, the update is queued on the application event loop. JavaScript reaches the
     * same operation through the built-in `window.setTitle` RPC used by `@enaium/tri-api/window`.
     */
    public fun setTitle(title: String) {
        check(!closed) { "TriDesktopApplication is closed" }
        desiredTitle = title
        val application = application ?: return
        val window = window ?: return
        application.post { window.title = title }
    }

    /**
     * Replaces the application-level menu with [menu].
     *
     * The menu may be set before or after [run]. Clicks are delivered through the [MENU_EVENT]
     * runtime event as `{"id":"..."}`. On macOS the first root submenu is the application menu.
     */
    public fun setMenu(menu: TriMenu) {
        customMenu = menu
        val application = application ?: return
        if (webview == null) return
        application.post { installCustomMenu(menu) }
    }

    private fun installCustomMenu(menu: TriMenu) {
        installPlatformAppMenu(menu, ::emitMenuAction)
    }

    private fun clearMenu() {
        customMenu = null
        val application = application ?: return
        if (webview == null) return
        application.post { disposePlatformAppMenu() }
    }

    private fun emitMenuAction(id: String) {
        runtime.events.emit(MENU_EVENT, buildJsonObject { put("id", id) })
    }

    private fun cleanup() {
        runtime.rpc.unregister(WINDOW_SET_TITLE)
        runtime.rpc.unregister(MENU_SET)
        runtime.rpc.unregister(MENU_CLEAR)
        disposePlatformAppMenu()
        closeQuietly { runtime.close() }
        closeQuietly { window?.close() }
        closeQuietly { icon?.close() }
        closeQuietly { application?.close() }
        window = null
        webview = null
        icon = null
        application = null
    }

    public companion object {
        /** Built-in event emitted when a native application menu item is clicked. */
        public const val MENU_EVENT: String = "tri:menu"

        private const val WINDOW_SET_TITLE: String = "window.setTitle"
        private const val MENU_SET: String = "menu.set"
        private const val MENU_CLEAR: String = "menu.clear"

        /** Emitted after the desktop window becomes visible. */
        public const val WINDOW_CREATED_EVENT: String = "tri:window:created"

        /** Emitted when the desktop window is destroyed. */
        public const val WINDOW_DESTROYED_EVENT: String = "tri:window:destroyed"

        /** Emitted with `{ width, height }` when the window size changes. */
        public const val WINDOW_RESIZED_EVENT: String = "tri:window:resized"

        /** Emitted with `{ focused: true }` when the window gains focus. */
        public const val WINDOW_FOCUS_EVENT: String = "tri:window:focus"

        /** Emitted with `{ focused: false }` when the window loses focus. */
        public const val WINDOW_BLUR_EVENT: String = "tri:window:blur"

        /** Emitted with `{ minimized: Boolean }` when the minimized state changes. */
        public const val WINDOW_MINIMIZED_EVENT: String = "tri:window:minimized"

        /** Emitted with `{ maximized: Boolean }` when the maximized state changes. */
        public const val WINDOW_MAXIMIZED_EVENT: String = "tri:window:maximized"

        /** Emitted with `{ decoration: String, value: Int }` when decorations change. */
        public const val WINDOW_DECORATED_EVENT: String = "tri:window:decorated"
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
