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

import androidx.activity.ComponentActivity
import android.os.Bundle
import cn.enaium.tri.TriRuntime

/**
 * Activity wrapper that owns a [TriRuntime] and a [TriAndroidWebView].
 *
 * Subclasses provide the runtime configuration/resources ([createRuntime]), may customize the
 * native window in [configureWindow], and register APIs in [configure]. Content-view wiring,
 * webview bootstrap and teardown are handled here.
 *
 * Platform-specific window behavior (immersive fullscreen, keeping the screen on, cutout mode,
 * etc.) intentionally stays in application code via [configureWindow], so applications can still
 * write native platform code without changing this library.
 */
public abstract class TriAndroidActivity : ComponentActivity() {
    private var runtime: TriRuntime? = null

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

    final override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureWindow()

        val runtime = createRuntime()
        runtime.platformContext = this
        this.runtime = runtime

        try {
            configure(runtime)
            val webView = TriAndroidWebView(this, runtime.config, runtime.resources)
            setContentView(webView.view)
            runtime.start(webView)
        } catch (throwable: Throwable) {
            runtime.close()
            this.runtime = null
            throw throwable
        }
    }

    final override fun onDestroy() {
        runtime?.close()
        runtime = null
        super.onDestroy()
    }
}
