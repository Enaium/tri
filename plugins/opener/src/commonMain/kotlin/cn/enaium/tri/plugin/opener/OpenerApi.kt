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

package cn.enaium.tri.plugin.opener

import cn.enaium.tri.annotations.TriApi
import kotlinx.serialization.Serializable

/**
 * Opens URLs through the platform's default apps.
 *
 * The methods mirror cmp-open-url: [openUrl] uses the default handler, [openInBrowser] forces a
 * browser, [openInApp] uses Custom Tabs or SFSafariViewController where the platform has an
 * in-app browser, and [openWithApp] provides a hint for email, maps, phone, SMS, or a specific
 * Android package.
 */
@TriApi(name = "opener", rpcPrefix = "plugin.opener")
public interface OpenerApi {
    /** Opens [url] with the platform default handler. */
    public suspend fun openUrl(url: String): Boolean

    /** Opens [url] in the system browser rather than an app that claims the URL. */
    public suspend fun openInBrowser(url: String): Boolean

    /** Opens [url] in an in-app browser where supported, otherwise the system browser. */
    public suspend fun openInApp(url: String): Boolean

    /**
     * Opens [url] with a preferred app category.
     *
     * [packageName] is required only for [OpenerAppHint.CUSTOM] and is Android-only.
     */
    public suspend fun openWithApp(
        url: String,
        appHint: OpenerAppHint? = null,
        packageName: String? = null,
    ): OpenerResult

    /** Returns whether the platform has a handler for [url] without opening it. */
    public suspend fun canOpen(url: String): Boolean
}

/** Serializable equivalent of cmp-open-url's [com.mobilebytelabs.kmptoolkit.openurl.AppHint]. */
@Serializable
public enum class OpenerAppHint {
    DEFAULT,
    BROWSER,
    EMAIL,
    MAPS,
    PHONE,
    SMS,
    CUSTOM,
}

/** Outcome of [OpenerApi.openWithApp]. */
@Serializable
public data class OpenerResult(
    public val status: OpenerStatus,
    public val message: String? = null,
)

/** Result category returned by [OpenerResult]. */
@Serializable
public enum class OpenerStatus {
    SUCCESS,
    NO_HANDLER,
    ERROR,
}
