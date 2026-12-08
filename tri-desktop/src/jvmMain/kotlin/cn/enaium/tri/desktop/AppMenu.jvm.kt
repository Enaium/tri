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

package cn.enaium.tri.desktop

import cn.enaium.tri.menu.TriMenu
import cn.enaium.tri.menu.TriMenuItem
import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemorySegment
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout
import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles
import java.lang.invoke.MethodType
import java.nio.file.Files
import java.nio.file.StandardCopyOption

internal actual fun installPlatformAppMenu(menu: TriMenu, onAction: (String) -> Unit): Boolean {
    return DesktopMenuNative.install(menu.toNativeMenuJson(), onAction)
}

internal actual fun disposePlatformAppMenu() {
    DesktopMenuNative.dispose()
}

/**
 * FFM is stable on the project's JDK 25 baseline and keeps the bridge ABI plain C. Kotlin/Native
 * owns all platform menu code; this class only loads the matching library and maps the functions.
 */
private object DesktopMenuNative {
    private val bridge: NativeMenuBridge? by lazy(::loadBridge)

    fun install(json: String, onAction: (String) -> Unit): Boolean {
        val native = bridge ?: return false
        return runCatching { native.install(json, onAction) }.getOrDefault(false)
    }

    fun dispose() {
        bridge?.dispose()
    }

    private fun loadBridge(): NativeMenuBridge? = runCatching {
        val library = libraryResource() ?: return@runCatching null
        val resource = DesktopMenuNative::class.java.getResourceAsStream(library.resource)
            ?: return@runCatching null
        val file = Files.createTempFile("tri-menu-bridge", library.suffix)
        file.toFile().deleteOnExit()
        resource.use { input ->
            Files.copy(input, file, StandardCopyOption.REPLACE_EXISTING)
        }
        NativeMenuBridge.load(file)
    }.getOrNull()
}

private data class MenuLibrary(val resource: String, val suffix: String)

private fun libraryResource(): MenuLibrary? {
    val os = System.getProperty("os.name").orEmpty().lowercase()
    val arch = System.getProperty("os.arch").orEmpty().lowercase()
    return when {
        os.contains("mac") -> MenuLibrary("/macos/tri-menu-bridge.dylib", ".dylib")
        os.contains("win") -> MenuLibrary("/windows/tri-menu-bridge.dll", ".dll")
        os.contains("linux") -> {
            val directory = if (arch.contains("aarch64") || arch.contains("arm64")) {
                "linux-arm64"
            } else {
                "linux-x64"
            }
            MenuLibrary("/$directory/tri-menu-bridge.so", ".so")
        }

        else -> null
    }
}

private class NativeMenuBridge private constructor(
    private val lookup: SymbolLookup,
    private val installHandle: MethodHandle,
    private val disposeHandle: MethodHandle,
    private val linker: Linker,
) {
    private var callback: MenuCallback? = null

    // The native side stores this upcall pointer; keep the segment strongly reachable.
    private var callbackStub: MemorySegment? = null

    fun install(json: String, onAction: (String) -> Unit): Boolean {
        val callback = MenuCallbackImpl(onAction)
        val callbackHandle = MethodHandles.lookup().findVirtual(
            MenuCallback::class.java,
            "invoke",
            MethodType.methodType(Void.TYPE, MemorySegment::class.java),
        ).bindTo(callback)
        val callbackStub = linker.upcallStub(
            callbackHandle,
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS),
            Arena.global(),
        )

        Arena.ofConfined().use { arena ->
            val nativeJson = arena.allocateFrom(json)
            val installed = installHandle.invokeWithArguments(nativeJson, callbackStub) as Int
            if (installed != 0) {
                this.callback = callback
                this.callbackStub = callbackStub
            }
            return installed != 0
        }
    }

    fun dispose() {
        if (callback == null) return
        runCatching { disposeHandle.invokeWithArguments() }
        callback = null
        callbackStub = null
    }

    companion object {
        fun load(path: java.nio.file.Path): NativeMenuBridge {
            val linker = Linker.nativeLinker()
            val lookup = SymbolLookup.libraryLookup(path, Arena.global())
            val installHandle = linker.downcallHandle(
                lookup.find("tri_menu_install").orElseThrow(),
                FunctionDescriptor.of(
                    ValueLayout.JAVA_INT,
                    ValueLayout.ADDRESS,
                    ValueLayout.ADDRESS,
                ),
            )
            val disposeHandle = linker.downcallHandle(
                lookup.find("tri_menu_dispose").orElseThrow(),
                FunctionDescriptor.ofVoid(),
            )
            return NativeMenuBridge(lookup, installHandle, disposeHandle, linker)
        }
    }
}

private fun interface MenuCallback {
    fun invoke(id: MemorySegment)
}

private class MenuCallbackImpl(
    private val onAction: (String) -> Unit,
) : MenuCallback {
    override fun invoke(id: MemorySegment) {
        onAction(id.reinterpret(Long.MAX_VALUE).getString(0))
    }
}
