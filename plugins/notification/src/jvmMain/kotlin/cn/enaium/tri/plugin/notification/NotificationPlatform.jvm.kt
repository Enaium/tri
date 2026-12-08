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
import kotlinx.coroutines.suspendCancellableCoroutine
import java.awt.Color
import java.awt.EventQueue
import java.awt.GraphicsEnvironment
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.image.BufferedImage
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal actual fun createNotificationPlatform(context: TriPluginContext): NotificationPlatform =
    JvmNotificationPlatform()

private class JvmNotificationPlatform : NotificationPlatform {
    private val osName = System.getProperty("os.name").orEmpty().lowercase()
    private val backend: JvmBackend = when {
        osName.contains("mac") -> JvmCommandBackend(
            available = File("/usr/bin/osascript").canExecute(),
            command = { title, body -> listOf("/usr/bin/osascript", "-e", appleScript(title, body)) },
        )

        osName.contains("linux") -> JvmCommandBackend(
            available = commandAvailable("notify-send"),
            command = { title, body ->
                listOf("notify-send", "--app-name=Tri", "--", title, body.orEmpty())
            },
        )

        else -> JvmTrayBackend()
    }

    override suspend fun isPermissionGranted(): Boolean = true

    override suspend fun requestPermission(): NotificationPermission = NotificationPermission.GRANTED

    override suspend fun send(title: String, body: String?) {
        if (!backend.available) {
            throw NotificationUnavailableException("No native notification backend is available")
        }
        backend.send(title, body)
    }

    override fun close() {
        backend.close()
    }

    private fun commandAvailable(command: String): Boolean = try {
        val process = ProcessBuilder("/bin/sh", "-c", "command -v ${shellQuote(command)}").start()
        process.inputStream.readBytes()
        process.waitFor() == 0
    } catch (_: Throwable) {
        false
    }

    private fun appleScript(title: String, body: String?): String =
        "display notification ${appleScriptString(body.orEmpty())} with title ${appleScriptString(title)}"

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

private interface JvmBackend {
    val available: Boolean

    suspend fun send(title: String, body: String?)

    fun close() {}
}

private class JvmCommandBackend(
    override val available: Boolean,
    private val command: (String, String?) -> List<String>,
) : JvmBackend {
    override suspend fun send(title: String, body: String?) {
        val process = try {
            ProcessBuilder(command(title, body)).redirectErrorStream(true).start()
        } catch (error: Throwable) {
            throw NotificationUnavailableException("Unable to start the notification command", error)
        }
        val output = process.inputStream.bufferedReader().use { it.readText() }
        val status = process.waitFor()
        if (status != 0) {
            throw NotificationUnavailableException(
                "Notification command exited with status $status${output.takeIf { it.isNotBlank() }?.let { ": $it" }.orEmpty()}",
            )
        }
    }
}

private class JvmTrayBackend : JvmBackend {
    private var tray: SystemTray? = null
    private var trayIcon: TrayIcon? = null

    override val available: Boolean
        get() = !GraphicsEnvironment.isHeadless() && runCatching { SystemTray.isSupported() }.getOrDefault(false)

    override suspend fun send(title: String, body: String?) {
        if (!available) {
            throw NotificationUnavailableException("The current JVM desktop does not expose a system tray")
        }
        onEventDispatchThread {
            try {
                val icon = trayIcon ?: createTrayIcon()
                icon.displayMessage(title, body.orEmpty(), TrayIcon.MessageType.NONE)
            } catch (error: Throwable) {
                throw NotificationUnavailableException("Unable to show the system notification", error)
            }
        }
    }

    override fun close() {
        val icon = trayIcon ?: return
        val owner = tray
        trayIcon = null
        tray = null
        EventQueue.invokeLater {
            try {
                owner?.remove(icon)
            } catch (_: Throwable) {
                // The desktop may already be shutting down; removing a tray icon is best effort.
            }
        }
    }

    private fun createTrayIcon(): TrayIcon {
        val owner = SystemTray.getSystemTray()
        // A tray icon is required by AWT even though the notification itself owns the visible UI.
        val image = BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB)
        val graphics = image.createGraphics()
        try {
            graphics.color = Color(0x24, 0xC8, 0xDB)
            graphics.fillOval(0, 0, image.width, image.height)
        } finally {
            graphics.dispose()
        }
        val icon = TrayIcon(image, "Tri Notifications").apply { isImageAutoSize = true }
        owner.add(icon)
        tray = owner
        trayIcon = icon
        return icon
    }

    private suspend fun <T> onEventDispatchThread(block: () -> T): T =
        suspendCancellableCoroutine { continuation ->
            EventQueue.invokeLater {
                if (!continuation.isActive) return@invokeLater
                try {
                    continuation.resume(block())
                } catch (error: Throwable) {
                    continuation.resumeWithException(error)
                }
            }
        }
}
