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

import cn.enaium.tri.plugin.TriPlugin
import cn.enaium.tri.plugin.TriPluginContext
import cn.enaium.tri.rpc.TriRpcException
import kotlinx.coroutines.CancellationException

/**
 * Exposes native local notifications to JavaScript.
 *
 * RPC methods:
 *
 * | Method | Arguments | Result |
 * | --- | --- | --- |
 * | `plugin.notification.isPermissionGranted` | none | boolean |
 * | `plugin.notification.requestPermission` | none | `GRANTED`, `DENIED`, or `DEFAULT` |
 * | `plugin.notification.sendNotification` | `options` | null |
 *
 * Android and iOS ask the user through their native permission APIs. Desktop targets report
 * permission as granted; sending reports `NOTIFICATION_UNAVAILABLE` when no backend is present.
 */
private class NotificationPlatformOverride(val platform: NotificationPlatform)

public class NotificationPlugin private constructor(
    private val override: NotificationPlatformOverride?,
) : TriPlugin {
    public constructor() : this(null)

    internal constructor(platform: NotificationPlatform) : this(NotificationPlatformOverride(platform))

    override val id: String = "notification"

    override fun install(context: TriPluginContext) {
        val platform = override?.platform ?: createNotificationPlatform(context)
        val backend = NotificationBackend(platform)
        try {
            context.registerNotificationApi(backend)
            context.onDispose(platform::close)
        } catch (throwable: Throwable) {
            platform.close()
            throw throwable
        }
    }

    public companion object {
        public const val ID: String = "notification"
    }
}

private class NotificationBackend(
    private val platform: NotificationPlatform,
) : NotificationApi {
    override suspend fun isPermissionGranted(): Boolean = guarded {
        platform.isPermissionGranted()
    }

    override suspend fun requestPermission(): NotificationPermission = guarded {
        platform.requestPermission()
    }

    override suspend fun sendNotification(options: NotificationOptions) {
        guarded {
            if (options.title.isBlank()) {
                throw TriRpcException("INVALID_ARGUMENTS", "Notification title must not be blank")
            }
            if (!platform.isPermissionGranted()) {
                throw NotificationPermissionDeniedException("Notification permission was not granted")
            }
            platform.send(options.title, options.body?.takeIf { it.isNotEmpty() })
        }
    }

    private suspend fun <T> guarded(block: suspend () -> T): T =
        try {
            block()
        } catch (error: TriRpcException) {
            throw error
        } catch (error: CancellationException) {
            throw error
        } catch (error: NotificationPermissionDeniedException) {
            throw TriRpcException(
                code = "NOTIFICATION_PERMISSION_DENIED",
                message = error.message ?: "Notification permission was not granted",
                cause = error,
            )
        } catch (error: NotificationUnavailableException) {
            throw TriRpcException(
                code = "NOTIFICATION_UNAVAILABLE",
                message = error.message ?: "Native notifications are unavailable",
                cause = error,
            )
        } catch (error: Throwable) {
            throw TriRpcException(
                code = "NOTIFICATION_ERROR",
                message = error.message ?: "Notification operation failed",
                cause = error,
            )
        }
}
