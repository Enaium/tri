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
    MacosNotificationPlatform()

/**
 * macOS notifications go through Script Editor because `NSUserNotificationCenter` was removed
 * from the macOS 27 SDK and `UNUserNotificationCenter` crashes for unbundled command-line apps.
 * This is the same Notification Center surface; packaged apps can replace the backend later.
 */
private class MacosNotificationPlatform : NotificationPlatform {
    override suspend fun isPermissionGranted(): Boolean = true

    override suspend fun requestPermission(): NotificationPermission = NotificationPermission.GRANTED

    override suspend fun send(title: String, body: String?) {
        if (!hasOsascript()) {
            throw NotificationUnavailableException("osascript is unavailable")
        }
        val script = buildString {
            append("display notification ")
            append(appleScriptString(body.orEmpty()))
            append(" with title ")
            append(appleScriptString(title))
        }
        val status = runCommand("osascript -e ${shellQuote(script)}")
        if (status != 0) {
            throw NotificationUnavailableException("osascript exited with status $status")
        }
    }

    private fun hasOsascript(): Boolean =
        system("test -x /usr/bin/osascript") == 0

    private fun runCommand(command: String): Int {
        val pipe = popen(command, "w")
            ?: throw NotificationUnavailableException("Unable to start osascript")
        return try {
            pclose(pipe)
        } catch (error: Throwable) {
            throw NotificationUnavailableException("osascript failed", error)
        }
    }

    private fun appleScriptString(value: String): String = buildString(value.length + 2) {
        append('"')
        for (character in value) {
            when (character) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                else -> append(character)
            }
        }
        append('"')
    }

    private fun shellQuote(value: String): String =
        "'" + value.replace("'", "'\\''") + "'"
}
