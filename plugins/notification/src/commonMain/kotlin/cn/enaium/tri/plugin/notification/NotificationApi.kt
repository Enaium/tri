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

package cn.enaium.tri.plugin.notification

import cn.enaium.tri.annotations.TriApi
import kotlinx.serialization.Serializable

/**
 * Sends local notifications through the operating system's notification centre.
 *
 * Check [isPermissionGranted] before sending. On Android 13+ and iOS the system may require an
 * explicit user grant; call [requestPermission] first. Desktop targets report permission as
 * granted and report `NOTIFICATION_UNAVAILABLE` when no backend is present.
 */
@TriApi(name = "notification", rpcPrefix = "plugin.notification")
public interface NotificationApi {
    /**
     * Returns whether the app has notification permission. Desktop targets report true because
     * they have no separate permission prompt; sending still needs a working backend.
     */
    public suspend fun isPermissionGranted(): Boolean

    /** Requests notification permission when the platform supports it. */
    public suspend fun requestPermission(): NotificationPermission

    /** Posts a notification. */
    public suspend fun sendNotification(options: NotificationOptions)
}

/** Content of a local notification. */
@Serializable
public data class NotificationOptions(
    public val title: String,
    public val body: String? = null,
)

/** Result of [NotificationApi.requestPermission]. */
@Serializable
public enum class NotificationPermission {
    /** The app may post notifications. */
    GRANTED,

    /** The user rejected notifications or the backend is unavailable. */
    DENIED,

    /** The platform has not asked the user yet. */
    DEFAULT,
}
