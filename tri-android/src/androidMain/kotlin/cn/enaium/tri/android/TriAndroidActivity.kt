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

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import cn.enaium.tri.TriInsets
import cn.enaium.tri.TriRuntime

/**
 * Activity wrapper that owns a [TriRuntime] and a [TriAndroidWebViewStrategy].
 *
 * Subclasses provide the runtime configuration/resources ([createRuntime]), may customize the
 * native window in [configureWindow], choose an engine in [createWebView], and register APIs in
 * [configure]. Content-view wiring, webview bootstrap and teardown are handled here.
 *
 * Platform-specific window behavior (immersive fullscreen, keeping the screen on, cutout mode,
 * etc.) intentionally stays in application code via [configureWindow], so applications can still
 * write native platform code without changing this library.
 *
 * Android 15 edge-to-edge is enabled by the base activity. The WebView stays full-window and the
 * current system-bar and display-cutout insets are published to JavaScript through
 * `tri.system.getInsets()` and the `tri:insets` event.
 *
 * System back first walks the WebView history. At the root page it falls through to the platform
 * back behavior so the activity can finish normally.
 */
public abstract class TriAndroidActivity : ComponentActivity() {
    private var runtime: TriRuntime? = null
    private var webView: TriAndroidWebViewStrategy? = null

    /** Creates the runtime with application resources and configuration. */
    protected abstract fun createRuntime(): TriRuntime

    /**
     * Called on the UI thread after `super.onCreate` and before the WebView is created.
     *
     * This is the place for application-specific native window configuration.
     */
    protected open fun configureWindow() {
    }

    /**
     * Registers RPC/event handlers before the page is loaded.
     *
     * Called on the UI thread, after [createRuntime] and before the WebView starts loading.
     */
    protected open fun configure(runtime: TriRuntime) {
    }

    /**
     * Chooses the Android webview engine. The default is the system WebView; return
     * [GeckoViewTriWebView] to opt into GeckoView after adding GeckoView to the application.
     */
    protected open fun createWebView(runtime: TriRuntime): TriAndroidWebViewStrategy =
        TriAndroidWebView(this, runtime.config, runtime.resources)

    final override fun onCreate(savedInstanceState: Bundle?) {
        // Android 15 enforces edge-to-edge for targetSdk 35+. Accept it and expose insets
        // instead of trying to opt out of the platform behavior.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        configureWindow()

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    val current = webView
                    if (current != null && current.canGoBack) {
                        current.goBack()
                    } else {
                        // Do not swallow the back gesture when the page is already at its root.
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            },
        )

        val runtime = createRuntime()
        runtime.platformContext = this
        this.runtime = runtime

        try {
            configure(runtime)
            val androidWebView = createWebView(runtime)
            webView = androidWebView
            setContentView(androidWebView.view)
            installInsets(runtime, androidWebView)
            runtime.start(androidWebView)
        } catch (throwable: Throwable) {
            webView?.close()
            webView = null
            runtime.close()
            this.runtime = null
            throw throwable
        }
    }

    private fun installInsets(runtime: TriRuntime, webView: TriAndroidWebViewStrategy) {
        ViewCompat.setOnApplyWindowInsetsListener(webView.view) { view, windowInsets ->
            val bars = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
            )
            val density = view.resources.displayMetrics.density.toDouble()
            runtime.insets = TriInsets(
                top = bars.top / density,
                right = bars.right / density,
                bottom = bars.bottom / density,
                left = bars.left / density,
            )
            windowInsets
        }
        ViewCompat.requestApplyInsets(webView.view)
    }

    override fun onPause() {
        webView?.onPause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        webView?.onResume()
    }

    final override fun onDestroy() {
        webView?.close()
        webView = null
        runtime?.close()
        runtime = null
        super.onDestroy()
    }
}
