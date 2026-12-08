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

package cn.enaium.tri.plugin.deeplinking

import cn.enaium.tri.annotations.TriApi
import kotlinx.serialization.Serializable

/**
 * Deep-link intake and inspection for JavaScript.
 *
 * The plugin listens to cmp-deep-link's process-wide incoming stream and emits every parsed link
 * as the `plugin.deep-linking.link` event. The event and [lastLink] both serve cold starts: a link
 * delivered before the webview finished loading is still available after the runtime starts.
 */
@TriApi(name = "deep-linking", rpcPrefix = "plugin.deep-linking")
public interface DeepLinkingApi {
    /**
     * Parses [uri], publishes it to all deep-link listeners, and returns the parsed value.
     *
     * Platform intake code can also feed cmp-deep-link directly; this method is for JavaScript
     * and for tests that do not have an OS callback.
     */
    public suspend fun handle(uri: String): DeepLinkInfo

    /** The most recent link, including one delivered before the plugin was installed. */
    public suspend fun lastLink(): DeepLinkInfo?

    /** Clears the most recent link so it is not processed again. */
    public suspend fun clear()
}

/** Serializable snapshot of a cmp-deep-link [com.mobilebytelabs.kmptoolkit.deeplink.DeepLink]. */
@Serializable
public data class DeepLinkInfo(
    public val raw: String,
    public val scheme: String,
    public val host: String,
    public val path: String,
    public val pathSegments: List<String>,
    public val queryParams: Map<String, String>,
    public val fragment: String?,
    /** ISO-8601 instant at which the link was received. */
    public val timestamp: String,
)
