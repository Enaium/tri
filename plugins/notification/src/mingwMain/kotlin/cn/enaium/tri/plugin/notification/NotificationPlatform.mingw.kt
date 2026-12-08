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
import kotlinx.cinterop.toLong
import platform.windows.SW_HIDE
import platform.windows.ShellExecuteW

internal actual fun createNotificationPlatform(context: TriPluginContext): NotificationPlatform =
    MingwNotificationPlatform()

private class MingwNotificationPlatform : NotificationPlatform {
    override suspend fun isPermissionGranted(): Boolean = true

    override suspend fun requestPermission(): NotificationPermission = NotificationPermission.GRANTED

    override suspend fun send(title: String, body: String?) {
        val encoded = encodePowerShell(powerShellScript(title, body))
        val parameters =
            "-NoProfile -NonInteractive -WindowStyle Hidden -ExecutionPolicy Bypass -EncodedCommand $encoded"
        // ShellExecuteW starts PowerShell hidden without opening a console window. Windows has no
        // notification permission prompt; failures are surfaced by the OS/powerShell itself.
        val result = ShellExecuteW(
            null,
            "open",
            "powershell.exe",
            parameters,
            null,
            SW_HIDE,
        )
        if (result == null || result.toLong() <= 32) {
            throw NotificationUnavailableException("Unable to start Windows PowerShell")
        }
    }

    private fun powerShellScript(title: String, body: String?): String = buildString {
        append("\$ErrorActionPreference = 'Stop'\n")
        append(
            "[Windows.UI.Notifications.ToastNotificationManager, " +
                "Windows.UI.Notifications, ContentType = WindowsRuntime] | Out-Null\n",
        )
        append(
            "[Windows.Data.Xml.Dom.XmlDocument, Windows.Data.Xml.Dom.XmlDocument, " +
                "ContentType = WindowsRuntime] | Out-Null\n",
        )
        append("\$title = '").append(powerShellString(title)).append("'\n")
        append("\$body = '").append(powerShellString(body.orEmpty())).append("'\n")
        append(
            "\$xml = '<toast><visual><binding template=\"ToastGeneric\">' + " +
                "'<text>' + \$title + '</text><text>' + \$body + '</text>' + " +
                "'</binding></visual></toast>'\n",
        )
        append("\$document = New-Object Windows.Data.Xml.Dom.XmlDocument\n")
        append("\$document.LoadXml(\$xml)\n")
        append("\$toast = [Windows.UI.Notifications.ToastNotification]::new(\$document)\n")
        append(
            "[Windows.UI.Notifications.ToastNotificationManager]::CreateToastNotifier(" +
                "'{1AC14E77-02E7-4E5D-B744-2EB1AE5198B7}\\WindowsPowerShell\\v1.0\\powershell.exe'" +
                ").Show(\$toast)\n",
        )
    }

    private fun powerShellString(value: String): String =
        xmlEscape(value).replace("'", "''")

    private fun xmlEscape(value: String): String = buildString(value.length) {
        for (character in value) {
            when (character) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(character)
            }
        }
    }

    private fun encodePowerShell(script: String): String {
        val utf16 = ByteArray(script.length * 2)
        for ((index, character) in script.withIndex()) {
            val code = character.code
            utf16[index * 2] = code.toByte()
            utf16[index * 2 + 1] = (code shr 8).toByte()
        }
        return base64(utf16)
    }

    private fun base64(bytes: ByteArray): String {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        val output = StringBuilder((bytes.size + 2) / 3 * 4)
        var index = 0
        while (index < bytes.size) {
            val first = bytes[index++].toInt() and 0xFF
            val hasSecond = index < bytes.size
            val second = if (hasSecond) bytes[index++].toInt() and 0xFF else 0
            val hasThird = index < bytes.size
            val third = if (hasThird) bytes[index++].toInt() and 0xFF else 0

            output.append(alphabet[first shr 2])
            output.append(alphabet[((first and 0x03) shl 4) or (second shr 4)])
            output.append(if (hasSecond) alphabet[((second and 0x0F) shl 2) or (third shr 6)] else '=')
            output.append(if (hasThird) alphabet[third and 0x3F] else '=')
        }
        return output.toString()
    }
}
