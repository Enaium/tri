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

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlin.experimental.ExperimentalNativeApi::class)

package cn.enaium.tri.menu.bridge

import kotlinx.cinterop.CFunction
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.cstr
import kotlinx.cinterop.invoke
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.toKString

internal typealias BridgeCallback = CFunction<(CPointer<ByteVar>?) -> Unit>

/** Installs a menu from the same JSON schema used by the JVM bridge. */
public fun installNativeMenu(json: String, onAction: (String) -> Unit): Boolean =
    runCatching { installPlatformMenu(parseMenuJson(json), onAction) }.getOrDefault(false)

/** Disposes the platform menu installed by [installNativeMenu]. */
public fun disposeNativeMenu() {
    disposePlatformMenu()
}

@CName("tri_menu_install")
public fun triMenuInstall(
    json: CPointer<ByteVar>?,
    callback: CPointer<BridgeCallback>?,
): Int {
    if (json == null || callback == null) return 0
    val onAction: (String) -> Unit = { id ->
        memScoped { callback.invoke(id.cstr.ptr) }
    }
    return if (installNativeMenu(json.toKString(), onAction)) 1 else 0
}

@CName("tri_menu_dispose")
public fun triMenuDispose() {
    disposeNativeMenu()
}

/** Builds and installs a menu using the platform's native menu API. */
internal expect fun installPlatformMenu(menu: MenuModel, onAction: (String) -> Unit): Boolean

/** Removes and releases the platform menu installed by [installPlatformMenu]. */
internal expect fun disposePlatformMenu()
