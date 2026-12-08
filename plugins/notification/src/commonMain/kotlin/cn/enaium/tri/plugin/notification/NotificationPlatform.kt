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

import cn.enaium.tri.plugin.TriPluginContext

/** Platform notification backend. UI-sensitive implementations dispatch to their UI thread. */
internal interface NotificationPlatform : AutoCloseable {
    suspend fun isPermissionGranted(): Boolean

    suspend fun requestPermission(): NotificationPermission

    suspend fun send(title: String, body: String?)

    override fun close() {}
}

/** Creates the target-specific notification backend. */
internal expect fun createNotificationPlatform(context: TriPluginContext): NotificationPlatform

/** Raised when the platform notification permission was not granted. */
internal class NotificationPermissionDeniedException(message: String) : Exception(message)

/** Raised when the platform has no usable notification backend. */
internal class NotificationUnavailableException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
