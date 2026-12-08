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

package cn.enaium.tri.plugin.opener

import cn.enaium.tri.plugin.TriPlugin
import cn.enaium.tri.plugin.TriPluginContext
import cn.enaium.tri.rpc.TriRpcException
import com.mobilebytelabs.kmptoolkit.openurl.AppHint
import com.mobilebytelabs.kmptoolkit.openurl.OpenUrlResult
import com.mobilebytelabs.kmptoolkit.openurl.UrlLauncher
import com.mobilebytelabs.kmptoolkit.openurl.UrlLauncherImpl
import kotlinx.coroutines.CancellationException

/**
 * Exposes cmp-open-url to JavaScript.
 *
 * RPC methods:
 *
 * | Method | Arguments | Result |
 * | --- | --- | --- |
 * | `plugin.opener.openUrl` | `url` | boolean |
 * | `plugin.opener.openInBrowser` | `url` | boolean |
 * | `plugin.opener.openInApp` | `url` | boolean |
 * | `plugin.opener.openWithApp` | `url`, `appHint?`, `packageName?` | result |
 * | `plugin.opener.canOpen` | `url` | boolean |
 *
 * UIKit presentation must happen on the main thread, so platform calls are dispatched there on
 * Android and iOS. Desktop targets call the platform directly.
 */
private class UrlLauncherOverride(val launcher: UrlLauncher)

public class OpenerPlugin private constructor(
    private val injectedLauncher: UrlLauncherOverride?,
) : TriPlugin {
    public constructor() : this(null)

    internal constructor(launcher: UrlLauncher) : this(UrlLauncherOverride(launcher))

    override val id: String = "opener"

    override fun install(context: TriPluginContext) {
        context.registerOpenerApi(OpenerBackend(injectedLauncher?.launcher ?: UrlLauncherImpl()))
    }

    public companion object {
        public const val ID: String = "opener"
    }
}

private class OpenerBackend(
    private val launcher: UrlLauncher,
) : OpenerApi {
    override suspend fun openUrl(url: String): Boolean = guarded {
        requireUrl(url)
        runOnMainThread { launcher.open(url) }
    }

    override suspend fun openInBrowser(url: String): Boolean = guarded {
        requireUrl(url)
        runOnMainThread { launcher.openInBrowser(url) }
    }

    override suspend fun openInApp(url: String): Boolean = guarded {
        requireUrl(url)
        runOnMainThread { launcher.openInApp(url) }
    }

    override suspend fun openWithApp(
        url: String,
        appHint: OpenerAppHint?,
        packageName: String?,
    ): OpenerResult = guarded {
        requireUrl(url)
        val hint = appHint.toAppHint(packageName)
        runOnMainThread { launcher.openWith(url, hint) }.toOpenerResult()
    }

    override suspend fun canOpen(url: String): Boolean = guarded {
        requireUrl(url)
        runOnMainThread { launcher.canOpen(url) }
    }

    private fun requireUrl(url: String) {
        if (url.isBlank()) {
            throw TriRpcException("INVALID_ARGUMENTS", "URL must not be blank")
        }
    }

    private fun OpenerAppHint?.toAppHint(packageName: String?): AppHint = when (this ?: OpenerAppHint.DEFAULT) {
        OpenerAppHint.DEFAULT -> AppHint.DEFAULT
        OpenerAppHint.BROWSER -> AppHint.BROWSER
        OpenerAppHint.EMAIL -> AppHint.EMAIL
        OpenerAppHint.MAPS -> AppHint.MAPS
        OpenerAppHint.PHONE -> AppHint.PHONE
        OpenerAppHint.SMS -> AppHint.SMS
        OpenerAppHint.CUSTOM -> AppHint.Custom(
            packageName?.takeIf { it.isNotBlank() }
                ?: throw TriRpcException(
                    "INVALID_ARGUMENTS",
                    "packageName is required when appHint is CUSTOM",
                ),
        )
    }

    private fun OpenUrlResult.toOpenerResult(): OpenerResult = when (this) {
        OpenUrlResult.Success -> OpenerResult(OpenerStatus.SUCCESS)
        OpenUrlResult.NoHandler -> OpenerResult(OpenerStatus.NO_HANDLER)
        is OpenUrlResult.Error -> OpenerResult(OpenerStatus.ERROR, message)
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
                code = "OPENER_ERROR",
                message = error.message ?: "URL operation failed",
                cause = error,
            )
        }
}

/** Dispatches platform UI work to the main thread where the target requires it. */
internal expect suspend fun <T> runOnMainThread(block: () -> T): T
