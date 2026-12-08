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

import kotlinx.cinterop.ObjCAction
import platform.AppKit.NSApplication
import platform.AppKit.NSControlStateValueOff
import platform.AppKit.NSControlStateValueOn
import platform.AppKit.NSEventModifierFlagCommand
import platform.AppKit.NSEventModifierFlagControl
import platform.AppKit.NSEventModifierFlagOption
import platform.AppKit.NSEventModifierFlagShift
import platform.AppKit.NSMenu
import platform.AppKit.NSMenuItem
import platform.Foundation.NSSelectorFromString
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_sync
import platform.posix.pthread_main_np

private var bridgeMenu: NSMenu? = null
private val bridgeTargets = mutableListOf<BridgeAction>()

private class BridgeAction(
    private val id: String,
    private val onAction: (String) -> Unit,
) : NSObject() {
    @ObjCAction
    fun menuItemClicked(sender: NSMenuItem?) {
        onAction(id)
    }
}

internal actual fun installPlatformMenu(menu: MenuModel, onAction: (String) -> Unit): Boolean =
    runCatching {
        runOnMain {
            bridgeTargets.clear()
            val mainMenu = NSMenu("Main")
            menu.items.forEach { submenu ->
                mainMenu.addItem(buildSubmenu(submenu, onAction))
            }
            bridgeMenu = mainMenu
            NSApplication.sharedApplication().mainMenu = mainMenu
        }
        true
    }.getOrDefault(false)

internal actual fun disposePlatformMenu() {
    if (pthread_main_np() != 0) {
        disposeOnMain()
    } else {
        // Cleanup may run from a Saucer worker thread; AppKit requires the main queue.
        dispatch_async(dispatch_get_main_queue()) { disposeOnMain() }
    }
}

private fun disposeOnMain() {
    bridgeTargets.clear()
    bridgeMenu = null
    NSApplication.sharedApplication().mainMenu = null
}

private fun buildSubmenu(submenu: MenuSubmenu, onAction: (String) -> Unit): NSMenuItem {
    val item = NSMenuItem(
        title = submenu.title,
        action = null,
        keyEquivalent = "",
    )
    item.submenu = buildMenu(submenu.items, onAction)
    return item
}

private fun buildMenu(items: List<MenuItem>, onAction: (String) -> Unit): NSMenu =
    NSMenu("").also { menu ->
        items.forEach { item ->
            when (item) {
                is MenuItem.Submenu -> menu.addItem(buildSubmenu(item.value, onAction))
                is MenuItem.Action -> menu.addItem(buildAction(item, checked = false, onAction))
                is MenuItem.Check -> menu.addItem(buildAction(item, checked = true, onAction))
                MenuItem.Separator -> menu.addItem(NSMenuItem.separatorItem())
            }
        }
    }

private fun buildAction(
    item: MenuItem,
    checked: Boolean,
    onAction: (String) -> Unit,
): NSMenuItem {
    val id = when (item) {
        is MenuItem.Action -> item.id
        is MenuItem.Check -> item.id
        else -> error("not an action")
    }
    val title = when (item) {
        is MenuItem.Action -> item.title
        is MenuItem.Check -> item.title
        else -> error("not an action")
    }
    val accelerator = when (item) {
        is MenuItem.Action -> item.accelerator
        is MenuItem.Check -> item.accelerator
        else -> null
    }
    val enabled = when (item) {
        is MenuItem.Action -> item.enabled
        is MenuItem.Check -> item.enabled
        else -> true
    }
    val menuItem = NSMenuItem(
        title = title,
        action = NSSelectorFromString("menuItemClicked:"),
        keyEquivalent = accelerator?.key?.take(1)?.lowercase().orEmpty(),
    )
    val target = BridgeAction(id, onAction)
    menuItem.target = target
    menuItem.enabled = enabled
    bridgeTargets.add(target)

    if (checked) {
        menuItem.state = if ((item as MenuItem.Check).checked) {
            NSControlStateValueOn
        } else {
            NSControlStateValueOff
        }
    }
    if (accelerator != null) {
        menuItem.keyEquivalentModifierMask = accelerator.toModifierFlags()
    }
    return menuItem
}

private fun Accelerator.toModifierFlags(): ULong {
    var flags = 0uL
    if (command) flags = flags or NSEventModifierFlagCommand
    if (option) flags = flags or NSEventModifierFlagOption
    if (control) flags = flags or NSEventModifierFlagControl
    if (shift) flags = flags or NSEventModifierFlagShift
    return flags
}

private fun runOnMain(block: () -> Unit) {
    if (pthread_main_np() != 0) {
        block()
    } else {
        dispatch_sync(dispatch_get_main_queue(), block)
    }
}
