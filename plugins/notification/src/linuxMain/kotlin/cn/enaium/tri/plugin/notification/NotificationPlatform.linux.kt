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
import platform.posix.pclose
import platform.posix.popen
import platform.posix.system

internal actual fun createNotificationPlatform(context: TriPluginContext): NotificationPlatform =
    LinuxNotificationPlatform()

private class LinuxNotificationPlatform : NotificationPlatform {
    override suspend fun isPermissionGranted(): Boolean = true

    override suspend fun requestPermission(): NotificationPermission = NotificationPermission.GRANTED

    override suspend fun send(title: String, body: String?) {
        if (!hasNotifySend()) {
            throw NotificationUnavailableException(
                "notify-send is not installed; install libnotify-bin to use notifications",
            )
        }
        val command = buildString {
            append("notify-send --app-name=Tri -- ")
            append(shellQuote(title))
            append(' ')
            append(shellQuote(body.orEmpty()))
        }
        val status = runCommand(command)
        if (status != 0) {
            throw NotificationUnavailableException("notify-send exited with status $status")
        }
    }

    private fun hasNotifySend(): Boolean =
        system("command -v notify-send >/dev/null 2>&1") == 0

    private fun runCommand(command: String): Int {
        val pipe = popen(command, "w")
            ?: throw NotificationUnavailableException("Unable to start notify-send")
        return try {
            pclose(pipe)
        } catch (error: Throwable) {
            throw NotificationUnavailableException("notify-send failed", error)
        }
    }

    private fun shellQuote(value: String): String =
        "'" + value.replace("'", "'\\''") + "'"
}
