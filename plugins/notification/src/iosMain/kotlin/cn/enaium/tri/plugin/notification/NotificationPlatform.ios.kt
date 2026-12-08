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

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package cn.enaium.tri.plugin.notification

import cn.enaium.tri.plugin.TriPluginContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.Foundation.NSUUID
import platform.UserNotifications.UNAuthorizationStatus
import platform.UserNotifications.UNAuthorizationStatusAuthorized
import platform.UserNotifications.UNAuthorizationStatusDenied
import platform.UserNotifications.UNAuthorizationStatusEphemeral
import platform.UserNotifications.UNAuthorizationStatusNotDetermined
import platform.UserNotifications.UNAuthorizationStatusProvisional
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotification
import platform.UserNotifications.UNNotificationPresentationOptionBanner
import platform.UserNotifications.UNNotificationPresentationOptionSound
import platform.UserNotifications.UNNotificationPresentationOptions
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNUserNotificationCenter
import platform.UserNotifications.UNUserNotificationCenterDelegateProtocol
import platform.darwin.NSObject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal actual fun createNotificationPlatform(context: TriPluginContext): NotificationPlatform =
    IosNotificationPlatform()

private class IosNotificationPlatform : NotificationPlatform {
    private val center = UNUserNotificationCenter.currentNotificationCenter()
    private val delegate = ForegroundNotificationDelegate()
    private val previousDelegate = center.delegate

    init {
        // A delegate is required to show a local notification while the app is foregrounded.
        center.delegate = delegate
    }

    override suspend fun isPermissionGranted(): Boolean = when (authorizationStatus()) {
        UNAuthorizationStatusAuthorized,
        UNAuthorizationStatusProvisional,
        UNAuthorizationStatusEphemeral,
        -> true

        else -> false
    }

    override suspend fun requestPermission(): NotificationPermission = withContext(Dispatchers.Main) {
        when (authorizationStatus()) {
            UNAuthorizationStatusAuthorized,
            UNAuthorizationStatusProvisional,
            UNAuthorizationStatusEphemeral,
            -> NotificationPermission.GRANTED

            UNAuthorizationStatusDenied -> NotificationPermission.DENIED
            UNAuthorizationStatusNotDetermined -> requestAuthorization()
            else -> NotificationPermission.DEFAULT
        }
    }

    override suspend fun send(title: String, body: String?) {
        if (!isPermissionGranted()) {
            throw NotificationPermissionDeniedException("Notification permission was not granted")
        }
        withContext(Dispatchers.Main) {
            val content = UNMutableNotificationContent()
            content.setTitle(title)
            body?.let { content.setBody(it) }
            content.setSound(UNNotificationSound.defaultSound())
            val request = UNNotificationRequest.requestWithIdentifier(
                identifier = "tri-${NSUUID().UUIDString}",
                content = content,
                trigger = null,
            )
            suspendCancellableCoroutine { continuation ->
                center.addNotificationRequest(request) { error ->
                    if (error != null) {
                        continuation.resumeWithException(
                            NotificationUnavailableException(
                                "iOS rejected the notification: ${error.localizedDescription}",
                            ),
                        )
                    } else {
                        continuation.resume(Unit)
                    }
                }
            }
        }
    }

    override fun close() {
        if (center.delegate === delegate) {
            center.delegate = previousDelegate
        }
    }

    private suspend fun authorizationStatus(): UNAuthorizationStatus =
        suspendCancellableCoroutine { continuation ->
            center.getNotificationSettingsWithCompletionHandler { settings ->
                continuation.resume(settings?.authorizationStatus ?: UNAuthorizationStatusNotDetermined)
            }
        }

    private suspend fun requestAuthorization(): NotificationPermission =
        suspendCancellableCoroutine { continuation ->
            center.requestAuthorizationWithOptions(
                options = UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge,
            ) { granted, error ->
                if (error != null) {
                    continuation.resumeWithException(
                        NotificationUnavailableException(
                            "iOS rejected the notification permission request: ${error.localizedDescription}",
                        ),
                    )
                } else {
                    continuation.resume(
                        if (granted) NotificationPermission.GRANTED else NotificationPermission.DENIED,
                    )
                }
            }
        }
}

private class ForegroundNotificationDelegate :
    NSObject(),
    UNUserNotificationCenterDelegateProtocol {
    override fun userNotificationCenter(
        center: UNUserNotificationCenter,
        willPresentNotification: UNNotification,
        withCompletionHandler: (UNNotificationPresentationOptions) -> Unit,
    ) {
        withCompletionHandler(UNNotificationPresentationOptionBanner or UNNotificationPresentationOptionSound)
    }
}
