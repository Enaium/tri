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
 * Runtime configuration shared by every platform.
 *
 * Platform-only settings (window title, icon, activity, view controller, ...) live in the
 * corresponding platform module, never here.
 */
public data class TriConfig(
    /** Unique application id used by platforms that require one (desktop, Android). */
    public val appId: String = "cn.enaium.tri.app",
    /** Enables devtools, verbose RPC errors and disables resource caching. */
    public val debug: Boolean = false,
    /** File served when the webview opens. Relative to the web root, without a leading slash. */
    public val entry: String = "index.html",
    /** Custom URL scheme used by desktop and iOS. */
    public val scheme: String = "tri",
    /** Host used with [scheme]. */
    public val host: String = "localhost",
    /** When set, the webview loads this URL instead of the embedded resources. */
    public val devServerUrl: String? = null,
    /** Domain served through Android's `WebViewAssetLoader`. */
    public val androidAssetDomain: String = "appassets.androidplatform.net",
    /** Falls back to [entry] for extensionless paths, enabling HTML5 history routing. */
    public val spaFallback: Boolean = true,
) {
    init {
        require(entry.isNotBlank()) { "entry must not be blank" }
        require(!entry.startsWith("/")) { "entry must not start with '/'" }
        require(scheme.isNotBlank()) { "scheme must not be blank" }
        require(androidAssetDomain.isNotBlank()) { "androidAssetDomain must not be blank" }
    }

    /** URL of the embedded entry document. */
    public fun entryUrl(): String = "$scheme://$host/$entry"
}
