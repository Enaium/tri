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

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package cn.enaium.tri.menu.bridge

import kotlinx.cinterop.CFunction
import kotlinx.cinterop.UIntVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.alloc
import kotlinx.cinterop.cstr
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.staticCFunction
import kotlinx.cinterop.toCPointer
import kotlinx.cinterop.toLong
import kotlinx.cinterop.value
import platform.windows.*

private typealias WndProc = CFunction<(HWND?, UINT, WPARAM, LPARAM) -> LRESULT>

private var menuHandle: HMENU? = null
private var windowHandle: HWND? = null
private var previousWndProc: CPointer<WndProc>? = null
private var actionCallback: ((String) -> Unit)? = null
private val commandIds = mutableMapOf<Int, String>()
private var nextCommandId = 1000

internal fun installWin32Menu(menu: MenuModel, onAction: (String) -> Unit): Boolean {
    disposeWin32Menu()
    val window = findApplicationWindow() ?: return false
    val root = CreateMenu() ?: return false

    try {
        menu.items.forEach { submenu ->
            val popup = buildPopupMenu(submenu)
            if (popup == null) {
                DestroyMenu(root)
                return false
            }
            if (AppendMenuW(root, MF_POPUP.toUInt(), popup.toLong().toULong(), submenu.title) == 0) {
                DestroyMenu(popup)
                DestroyMenu(root)
                return false
            }
        }

        if (SetMenu(window, root) == 0) {
            DestroyMenu(root)
            return false
        }
        DrawMenuBar(window)

        windowHandle = window
        menuHandle = root
        actionCallback = onAction
        previousWndProc = SetWindowLongPtrW(
            window,
            GWLP_WNDPROC,
            staticCFunction(::windowProc).toLong(),
        ).toCPointer()

        if (previousWndProc == null) {
            disposeWin32Menu()
            return false
        }
        return true
    } catch (throwable: Throwable) {
        disposeMenuOnFailure(root)
        throw throwable
    }
}

internal fun disposeWin32Menu() {
    val window = windowHandle
    if (window != null && previousWndProc != null) {
        SetWindowLongPtrW(window, GWLP_WNDPROC, previousWndProc!!.toLong())
        SetMenu(window, null)
        DrawMenuBar(window)
    }
    menuHandle?.let { DestroyMenu(it) }
    menuHandle = null
    windowHandle = null
    previousWndProc = null
    actionCallback = null
    commandIds.clear()
    nextCommandId = 1000
}

private fun buildPopupMenu(submenu: MenuSubmenu): HMENU? {
    val popup = CreatePopupMenu() ?: return null
    submenu.items.forEach { item ->
        when (item) {
            is MenuItem.Submenu -> {
                val child = buildPopupMenu(item.value)
                if (child == null) {
                    DestroyMenu(popup)
                    return null
                }
                if (AppendMenuW(popup, MF_POPUP.toUInt(), child.toLong().toULong(), item.value.title) == 0) {
                    DestroyMenu(child)
                    return null
                }
            }

            is MenuItem.Action -> {
                val id = registerCommand(item.id)
                val label = item.title.withAccelerator(item.accelerator)
                var flags = MF_STRING
                if (!item.enabled) flags = flags or MF_GRAYED
                if (AppendMenuW(popup, flags.toUInt(), id.toULong(), label) == 0) {
                    return null
                }
            }

            is MenuItem.Check -> {
                val id = registerCommand(item.id)
                val label = item.title.withAccelerator(item.accelerator)
                var flags = MF_STRING
                if (item.checked) flags = flags or MF_CHECKED
                if (!item.enabled) flags = flags or MF_GRAYED
                if (AppendMenuW(popup, flags.toUInt(), id.toULong(), label) == 0) {
                    return null
                }
            }

            MenuItem.Separator -> {
                if (AppendMenuW(popup, MF_SEPARATOR.toUInt(), 0uL, null) == 0) {
                    return null
                }
            }
        }
    }
    return popup
}

private fun registerCommand(id: String): Int {
    val command = nextCommandId++
    commandIds[command] = id
    return command
}

private fun String.withAccelerator(accelerator: Accelerator?): String {
    if (accelerator == null) return this
    val modifiers = buildList {
        if (accelerator.control || accelerator.command) add("Ctrl")
        if (accelerator.option) add("Alt")
        if (accelerator.shift) add("Shift")
        add(accelerator.key.uppercase())
    }
    return "$this\t${modifiers.joinToString("+")}"
}

private fun findApplicationWindow(): HWND? {
    foundWindow = null
    EnumWindows(staticCFunction(::enumWindowsProc), 0L)
    return foundWindow ?: GetActiveWindow()
}

private var foundWindow: HWND? = null

private fun enumWindowsProc(window: HWND?, parameter: LPARAM): BOOL {
    if (window == null) return 1
    memScoped {
        val processId = alloc<UIntVar>()
        GetWindowThreadProcessId(window, processId.ptr)
        if (processId.value == GetCurrentProcessId() && IsWindowVisible(window) != 0) {
            foundWindow = window
            return 0
        }
    }
    return 1
}

private fun windowProc(
    window: HWND?,
    message: UINT,
    wParam: WPARAM,
    lParam: LPARAM,
): LRESULT {
    if (message == WM_COMMAND.toUInt()) {
        val command = (wParam and 0xffffu).toInt()
        commandIds[command]?.let { actionCallback?.invoke(it) }
        return 0
    }
    val previous = previousWndProc ?: return DefWindowProcW(window, message, wParam, lParam)
    return CallWindowProcW(previous.reinterpret(), window, message, wParam, lParam)
}

private fun disposeMenuOnFailure(menu: HMENU) {
    DestroyMenu(menu)
}
