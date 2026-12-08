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

import android.view.View
import cn.enaium.tri.TriWebView

/**
 * Android webview implementation selected by [TriAndroidActivity].
 *
 * The default is [TriAndroidWebView] (the system WebView). Applications can override
 * [TriAndroidActivity.createWebView] to return [GeckoViewTriWebView] instead. GeckoView is a
 * `compileOnly` dependency of tri-android, so the application must add the universal GeckoView artifact
 * for the strategy to work; the default system WebView does not need it.
 */
public interface TriAndroidWebViewStrategy : TriWebView {
    /** The native view inserted into the Activity content view. */
    public val view: View

    /** Whether [goBack] has somewhere to navigate in the session history. */
    public val canGoBack: Boolean

    /** Navigates one entry back in the session history. */
    public fun goBack()

    /** Notifies the engine that the Activity is no longer resumed. */
    public fun onPause() {
    }

    /** Notifies the engine that the Activity is resumed again. */
    public fun onResume() {
    }
}
