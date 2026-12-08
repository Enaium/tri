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

import cn.enaium.tri.TriRuntime
import cn.enaium.tri.rpc.TriRpcException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NotificationPluginTest {
    @Test
    fun exposesPermissionAndSendsNotification() = runTest {
        val platform = FakeNotificationPlatform()
        val runtime = TriRuntime()
        runtime.plugins.install(NotificationPlugin(platform))

        assertEquals(
            "true",
            runtime.rpc.dispatch("plugin.notification.isPermissionGranted", JsonArray(emptyList())).jsonPrimitive.content,
        )
        assertEquals(
            "GRANTED",
            runtime.rpc.dispatch("plugin.notification.requestPermission", JsonArray(emptyList())).jsonPrimitive.content,
        )

        runtime.rpc.dispatch(
            "plugin.notification.sendNotification",
            JsonArray(
                listOf(
                    buildJsonObject {
                        put("title", "Build finished")
                        put("body", "All targets compiled")
                    },
                ),
            ),
        )

        assertEquals(
            listOf<Pair<String, String?>>("Build finished" to "All targets compiled"),
            platform.sent,
        )
        runtime.close()
    }

    @Test
    fun rejectsBlankTitlesAndDeniedPermissions() = runTest {
        val platform = FakeNotificationPlatform(permissionGranted = false)
        val runtime = TriRuntime()
        runtime.plugins.install(NotificationPlugin(platform))

        val blankTitle = assertFailsWith<TriRpcException> {
            runtime.rpc.dispatch(
                "plugin.notification.sendNotification",
                JsonArray(listOf(buildJsonObject { put("title", "  ") })),
            )
        }
        assertEquals("INVALID_ARGUMENTS", blankTitle.code)

        val denied = assertFailsWith<TriRpcException> {
            runtime.rpc.dispatch(
                "plugin.notification.sendNotification",
                JsonArray(listOf(buildJsonObject { put("title", "Denied") })),
            )
        }
        assertEquals("NOTIFICATION_PERMISSION_DENIED", denied.code)
        assertTrue(platform.sent.isEmpty())
        assertFalse(platform.permissionGranted)
        runtime.close()
    }

    @Test
    fun mapsUnavailableBackends() = runTest {
        val platform = FakeNotificationPlatform(failure = NotificationUnavailableException("no backend"))
        val runtime = TriRuntime()
        runtime.plugins.install(NotificationPlugin(platform))

        val error = assertFailsWith<TriRpcException> {
            runtime.rpc.dispatch(
                "plugin.notification.sendNotification",
                JsonArray(listOf(buildJsonObject { put("title", "Unavailable") })),
            )
        }
        assertEquals("NOTIFICATION_UNAVAILABLE", error.code)
        runtime.close()
    }
}

private class FakeNotificationPlatform(
    var permissionGranted: Boolean = true,
    private val failure: Throwable? = null,
) : NotificationPlatform {
    val sent = mutableListOf<Pair<String, String?>>()

    override suspend fun isPermissionGranted(): Boolean = permissionGranted

    override suspend fun requestPermission(): NotificationPermission =
        if (permissionGranted) NotificationPermission.GRANTED else NotificationPermission.DENIED

    override suspend fun send(title: String, body: String?) {
        failure?.let { throw it }
        sent += title to body
    }
}
