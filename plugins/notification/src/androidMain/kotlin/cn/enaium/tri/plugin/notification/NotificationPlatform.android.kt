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

@file:Suppress("DEPRECATION")

package cn.enaium.tri.plugin.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import cn.enaium.tri.plugin.TriPluginContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger

internal actual fun createNotificationPlatform(context: TriPluginContext): NotificationPlatform {
    val activity = context.runtime.platformContext as? ComponentActivity
        ?: throw NotificationUnavailableException(
            "NotificationPlugin requires TriAndroidActivity (or another ComponentActivity) as platformContext",
        )
    return AndroidNotificationPlatform(activity)
}

private class AndroidNotificationPlatform(
    private val activity: ComponentActivity,
) : NotificationPlatform {
    private val notificationManager: NotificationManager? =
        activity.getSystemService(NotificationManager::class.java)
    private val notificationIds = AtomicInteger(1)
    private var pendingPermission: CompletableDeferred<Boolean>? = null

    private val permissionLauncher: ActivityResultLauncher<String> =
        activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            pendingPermission?.complete(granted)
            pendingPermission = null
        }

    override suspend fun isPermissionGranted(): Boolean = activity.hasNotificationPermission()

    override suspend fun requestPermission(): NotificationPermission = withContext(Dispatchers.Main) {
        if (activity.hasNotificationPermission()) {
            return@withContext NotificationPermission.GRANTED
        }

        val existing = pendingPermission
        if (existing != null) {
            return@withContext if (existing.await()) {
                NotificationPermission.GRANTED
            } else {
                NotificationPermission.DENIED
            }
        }

        val result = CompletableDeferred<Boolean>()
        pendingPermission = result
        try {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } catch (error: Throwable) {
            pendingPermission = null
            throw NotificationUnavailableException("Unable to request notification permission", error)
        }

        try {
            if (result.await()) NotificationPermission.GRANTED else NotificationPermission.DENIED
        } finally {
            if (pendingPermission === result) pendingPermission = null
        }
    }

    override suspend fun send(title: String, body: String?) = withContext(Dispatchers.Main) {
        if (!activity.hasNotificationPermission()) {
            throw NotificationPermissionDeniedException("Notification permission was not granted")
        }
        val manager = notificationManager
            ?: throw NotificationUnavailableException("Android NotificationManager is unavailable")

        ensureChannel(manager)
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(activity, CHANNEL_ID)
        } else {
            Notification.Builder(activity)
        }
        builder
            .setContentTitle(title)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent())
        body?.let { text ->
            builder.setContentText(text)
            if (text.length > 80) {
                builder.setStyle(Notification.BigTextStyle().bigText(text))
            }
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            builder.setPriority(Notification.PRIORITY_DEFAULT)
        }

        manager.notify(notificationIds.getAndIncrement(), builder.build())
    }

    override fun close() {
        pendingPermission?.cancel()
        pendingPermission = null
    }

    private fun ensureChannel(manager: NotificationManager) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Notifications", NotificationManager.IMPORTANCE_DEFAULT),
            )
        }
    }

    private fun openAppIntent(): PendingIntent {
        val launchIntent = activity.packageManager.getLaunchIntentForPackage(activity.packageName)
            ?: Intent(activity, activity.javaClass)
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            activity,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun ComponentActivity.hasNotificationPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private companion object {
        const val CHANNEL_ID = "tri.notifications"
    }
}
