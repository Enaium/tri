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

package cn.enaium.tri.plugin.deeplinking

import cn.enaium.tri.plugin.TriPlugin
import cn.enaium.tri.plugin.TriPluginContext
import cn.enaium.tri.rpc.TriRpcException
import com.mobilebytelabs.kmptoolkit.deeplink.DeepLink
import com.mobilebytelabs.kmptoolkit.deeplink.DeepLinkManager
import com.mobilebytelabs.kmptoolkit.deeplink.DeepLinkManagerImpl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import kotlinx.serialization.json.encodeToJsonElement

/**
 * Exposes cmp-deep-link deep links to JavaScript.
 *
 * RPC methods:
 *
 * | Method | Arguments | Result |
 * | --- | --- | --- |
 * | `plugin.deep-linking.handle` | `uri` | parsed link |
 * | `plugin.deep-linking.lastLink` | none | latest link or null |
 * | `plugin.deep-linking.clear` | none | null |
 *
 * It also emits `plugin.deep-linking.link` for each incoming link. The initial [DeepLinkManager.lastReceived]
 * value is emitted during installation so a cold-start link is not lost while the webview loads.
 */
private class DeepLinkManagerOverride(val manager: DeepLinkManager)

public class DeepLinkingPlugin private constructor(
    private val injectedManager: DeepLinkManagerOverride?,
) : TriPlugin {
    public constructor() : this(null)

    internal constructor(manager: DeepLinkManager) : this(DeepLinkManagerOverride(manager))

    override val id: String = "deep-linking"

    override fun install(context: TriPluginContext) {
        val manager = injectedManager?.manager ?: DeepLinkManagerImpl()
        context.registerDeepLinkingApi(DeepLinkingBackend(manager))

        val eventJob: Job = context.launch {
            manager.incoming.collect { link ->
                context.emit("link", context.runtime.json.encodeToJsonElement(link.toInfo()))
            }
        }
        context.onDispose { eventJob.cancel() }

        // Android can deliver the launch intent before the plugin is installed. Replaying the
        // latest value here covers that cold-start path; JS can also call lastLink explicitly.
        manager.lastReceived.value?.let { link ->
            context.emit("link", context.runtime.json.encodeToJsonElement(link.toInfo()))
        }
    }

    public companion object {
        public const val ID: String = "deep-linking"
    }
}

private class DeepLinkingBackend(
    private val manager: DeepLinkManager,
) : DeepLinkingApi {
    override suspend fun handle(uri: String): DeepLinkInfo = guarded {
        if (uri.isBlank()) {
            throw TriRpcException("INVALID_ARGUMENTS", "Deep-link URI must not be blank")
        }
        val link = try {
            DeepLink.parse(uri)
        } catch (error: Throwable) {
            throw TriRpcException(
                code = "INVALID_ARGUMENTS",
                message = "Invalid deep-link URI: $uri",
                cause = error,
            )
        }
        manager.handle(uri)
        link.toInfo()
    }

    override suspend fun lastLink(): DeepLinkInfo? = manager.lastReceived.value?.toInfo()

    override suspend fun clear() {
        manager.clear()
    }

    private suspend fun <T> guarded(block: suspend () -> T): T =
        try {
            block()
        } catch (error: TriRpcException) {
            throw error
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            throw TriRpcException(
                code = "DEEP_LINK_ERROR",
                message = error.message ?: "Deep-link operation failed",
                cause = error,
            )
        }
}

private fun DeepLink.toInfo(): DeepLinkInfo = DeepLinkInfo(
    raw = raw,
    scheme = scheme,
    host = host,
    path = path,
    pathSegments = pathSegments,
    queryParams = queryParams,
    fragment = fragment,
    timestamp = timestamp.toString(),
)
